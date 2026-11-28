package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.model.VideoComment
import com.example.data.model.VideoPost
import com.example.data.model.VideoTemplate
import com.example.data.repository.HrRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5000L

private fun <T> Flow<T>.toUiStateFlow(
    tag: String,
    fallbackError: String
): Flow<UiState<T>> = this
    .map<T, UiState<T>> { UiState.Success(it) }
    .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(tag, fallbackError, rootError)
        emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
    }

class MainViewModel(
    private val repository: HrRepository,
    val currentUserId: String
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val myProfileState: StateFlow<UiState<PublicProfile?>> =
        repository.observeMyProfile(currentUserId)
            .toUiStateFlow("MainVM", "Failed to load profile")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val allProfilesState: StateFlow<UiState<List<PublicProfile>>> =
        repository.observePublicProfiles(currentUserId)
            .toUiStateFlow("MainVM", "Failed to load creators")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val videosState: StateFlow<UiState<List<VideoPost>>> =
        repository.observeVideos(currentUserId)
            .toUiStateFlow("MainVM", "Failed to load video feed")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val likedVideoIds: StateFlow<Set<String>> =
        repository.observeLikedVideoIds(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptySet())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptySet()
            )

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        repository.observeConversations(currentUserId)
            .toUiStateFlow("MainVM", "Failed to load messages")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                val res = repository.ensureUserBootstrap(user)
                if (res.isFailure) {
                    _statusMessage.value = res.exceptionOrNull()?.localizedMessage ?: "Account setup failed"
                }
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun updateProfile(
        username: String,
        displayName: String,
        bio: String,
        avatarPreset: String,
        avatarData: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateProfile(
                uid = currentUserId,
                username = username,
                displayName = displayName,
                bio = bio,
                avatarPreset = avatarPreset,
                avatarData = avatarData
            )
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Profile updated"
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update profile"
            }
        }
    }

    fun publishVideo(
        profile: PublicProfile,
        caption: String,
        headlineOverlay: String,
        template: VideoTemplate,
        soundtrackTitle: String,
        durationSec: Long,
        localVideoPath: String?,
        videoUrl: String?,
        onPublished: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.publishVideo(
                profile = profile,
                caption = caption,
                headlineOverlay = headlineOverlay,
                template = template,
                soundtrackTitle = soundtrackTitle,
                durationSec = durationSec,
                localVideoPath = localVideoPath,
                videoUrl = videoUrl
            )
            _isBusy.value = false
            result.onSuccess {
                _statusMessage.value = "Reel published to HR Feed"
                onPublished()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Failed to publish reel"
            }
        }
    }

    fun toggleLike(video: VideoPost) {
        val isLiked = likedVideoIds.value.contains(video.id)
        viewModelScope.launch {
            val result = repository.toggleLike(currentUserId, video, isLiked)
            result.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not update like"
            }
        }
    }

    fun likeIfUnliked(video: VideoPost) {
        if (!likedVideoIds.value.contains(video.id)) {
            viewModelScope.launch {
                val result = repository.toggleLike(currentUserId, video, currentlyLiked = false)
                result.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not update like"
                }
            }
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            val result = repository.deleteVideo(currentUserId, videoId)
            result.onSuccess {
                _statusMessage.value = "Reel deleted"
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not delete reel"
            }
        }
    }

    fun addComment(profile: PublicProfile, videoId: String, text: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.addComment(profile, videoId, text)
            result.onSuccess { onSuccess() }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not post comment"
                }
        }
    }

    fun startOrOpenConversation(
        myProfile: PublicProfile,
        targetProfile: PublicProfile,
        onReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.getOrCreateConversation(myProfile, otherProfile = targetProfile)
            _isBusy.value = false
            result.onSuccess { convoId ->
                onReady(convoId)
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Could not open conversation"
            }
        }
    }

    fun shareVideoToUser(
        myProfile: PublicProfile,
        targetProfile: PublicProfile,
        video: VideoPost,
        note: String,
        onShared: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val convoRes = repository.getOrCreateConversation(myProfile, targetProfile)
            convoRes.onSuccess { convoId ->
                val participants = if (myProfile.userId == targetProfile.userId) {
                    listOf(myProfile.userId)
                } else {
                    listOf(myProfile.userId, targetProfile.userId).sorted()
                }
                val names = if (myProfile.userId == targetProfile.userId) {
                    mapOf(myProfile.userId to "${myProfile.displayName} (Saved)")
                } else {
                    mapOf(myProfile.userId to myProfile.displayName, targetProfile.userId to targetProfile.displayName)
                }
                val usernames = if (myProfile.userId == targetProfile.userId) {
                    mapOf(myProfile.userId to myProfile.username)
                } else {
                    mapOf(myProfile.userId to myProfile.username, targetProfile.userId to targetProfile.username)
                }
                val messageBody = note.trim().ifBlank { "Check out @${video.authorUsername}'s reel!" }
                val sendRes = repository.sendMessage(
                    conversationId = convoId,
                    participantIds = participants,
                    participantNames = names,
                    participantUsernames = usernames,
                    text = messageBody,
                    sharedVideoId = video.id,
                    sharedVideoCaption = video.caption
                )
                _isBusy.value = false
                sendRes.onSuccess {
                    _statusMessage.value = "Sent reel to @${targetProfile.username}"
                    onShared(convoId)
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to send reel"
                }
            }.onFailure { err ->
                _isBusy.value = false
                _statusMessage.value = err.localizedMessage ?: "Failed to open chat"
            }
        }
    }
}

class CommentsViewModel(
    repository: HrRepository,
    currentUserId: String,
    videoId: String
) : ViewModel() {
    val commentsState: StateFlow<UiState<List<VideoComment>>> =
        repository.observeComments(currentUserId, videoId)
            .toUiStateFlow("CommentsVM", "Failed to load comments")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )
}

class ChatViewModel(
    private val repository: HrRepository,
    val currentUserId: String,
    val conversationId: String
) : ViewModel() {
    private val _sendError = MutableStateFlow<String?>(null)
    val sendError: StateFlow<String?> = _sendError.asStateFlow()

    val messagesState: StateFlow<UiState<List<DirectMessage>>> =
        repository.observeMessages(currentUserId, conversationId)
            .toUiStateFlow("ChatVM", "Failed to load messages")
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun clearError() {
        _sendError.value = null
    }

    fun sendMessage(
        conversation: Conversation,
        text: String,
        onSent: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.sendMessage(
                conversationId = conversationId,
                participantIds = conversation.participantIds,
                participantNames = conversation.participantNames,
                participantUsernames = conversation.participantUsernames,
                text = text
            )
            result.onSuccess { onSent() }
                .onFailure { err ->
                    _sendError.value = err.localizedMessage ?: "Failed to send message"
                }
        }
    }
}
