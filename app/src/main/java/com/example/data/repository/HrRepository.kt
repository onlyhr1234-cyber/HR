package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.Conversation
import com.example.data.model.DirectMessage
import com.example.data.model.PublicProfile
import com.example.data.model.VideoComment
import com.example.data.model.VideoPost
import com.example.data.model.VideoTemplate
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class HrRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> guardedFlow(
        path: String,
        operationType: OperationType,
        uid: String,
        upstream: Flow<T>
    ): Flow<T> = upstream.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    suspend fun ensureUserBootstrap(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "Signed-in user mismatch" }

            // 1. Private user doc (PII isolated)
            val privateRef = db.collection("users").document(uid)
            val privateSnap = privateRef.get().await()
            val email = user.email?.takeIf { it.isNotBlank() } ?: "$uid@gmail.com"
            if (!privateSnap.exists()) {
                val privatePayload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                privateRef.set(privatePayload).await()
            }

            // 2. Public profile doc (no PII)
            val publicRef = db.collection("public_profiles").document(uid)
            val publicSnap = publicRef.get().await()
            if (!publicSnap.exists()) {
                val rawHandle = (user.email?.substringBefore("@") ?: user.displayName ?: "creator")
                    .lowercase()
                    .replace(Regex("[^a-z0-9_.]"), "")
                    .ifBlank { "creator" }
                val handle = if (rawHandle.length < 3) "${rawHandle}_hr" else rawHandle.take(30)
                val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: handle).take(50)

                val profilePayload = mapOf(
                    "userId" to uid,
                    "username" to handle,
                    "displayName" to displayName,
                    "bio" to "Sharing reels on HR",
                    "avatarPreset" to "crimson",
                    "visibility" to "public",
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "postsCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                publicRef.set(profilePayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<PublicProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "User ID mismatch" }
        val path = "public_profiles/$uid"
        emitAll(
            guardedFlow(
                path = path,
                operationType = OperationType.GET,
                uid = uid,
                upstream = db.collection("public_profiles").document(uid)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            snapshot.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        } else {
                            null
                        }
                    }
            )
        )
    }

    fun observePublicProfiles(uid: String): Flow<List<PublicProfile>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "User ID mismatch" }
        val path = "public_profiles"
        emitAll(
            guardedFlow(
                path = path,
                operationType = OperationType.LIST,
                uid = uid,
                upstream = db.collection("public_profiles")
                    .whereEqualTo("visibility", "public")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.displayName.lowercase() }
                    }
            )
        )
    }

    suspend fun updateProfile(
        uid: String,
        username: String,
        displayName: String,
        bio: String,
        avatarPreset: String,
        avatarData: String?
    ): Result<Unit> {
        val path = "public_profiles/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Cannot update another user's profile" }

            val cleanUsername = username.trim().lowercase()
            require(cleanUsername.length in 3..30 && cleanUsername.matches(Regex("^[a-zA-Z0-9_.]+$"))) {
                "Username must be 3-30 characters using letters, numbers, dots, or underscores."
            }
            val cleanDisplayName = displayName.trim()
            require(cleanDisplayName.length in 1..50) {
                "Display name must be 1-50 characters."
            }
            val cleanBio = bio.trim()
            require(cleanBio.length <= 160) {
                "Bio must be 160 characters or less."
            }
            if (avatarData != null) {
                require(avatarData.length <= 150_000) {
                    "Selected image is too large."
                }
            }

            val updates = mutableMapOf<String, Any>(
                "username" to cleanUsername,
                "displayName" to cleanDisplayName,
                "bio" to cleanBio,
                "avatarPreset" to avatarPreset.ifBlank { "crimson" },
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (avatarData != null) {
                updates["avatarData"] = avatarData
            }
            db.collection("public_profiles").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeVideos(uid: String): Flow<List<VideoPost>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "User ID mismatch" }
        val path = "videos"
        emitAll(
            guardedFlow(
                path = path,
                operationType = OperationType.LIST,
                uid = uid,
                upstream = db.collection("videos")
                    .whereEqualTo("visibility", "public")
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(VideoPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeLikedVideoIds(uid: String): Flow<Set<String>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "User ID mismatch" }
        val path = "users/$uid/liked_videos"
        emitAll(
            guardedFlow(
                path = path,
                operationType = OperationType.LIST,
                uid = uid,
                upstream = db.collection("users").document(uid).collection("liked_videos")
                    .snapshots()
                    .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
            )
        )
    }

    suspend fun publishVideo(
        profile: PublicProfile,
        caption: String,
        headlineOverlay: String,
        template: VideoTemplate,
        soundtrackTitle: String,
        durationSec: Long,
        localVideoPath: String?,
        videoUrl: String?
    ): Result<String> {
        var docPath = "videos"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Profile mismatch" }

            val cleanCaption = caption.trim()
            require(cleanCaption.length in 1..280) { "Caption must be 1-280 characters." }
            val cleanHeadline = headlineOverlay.trim().take(80)
            val cleanDuration = durationSec.coerceIn(1L, 180L)
            val cleanSoundtrack = soundtrackTitle.trim().ifBlank { template.soundtrackTitle }.take(80)

            val docRef = db.collection("videos").document()
            docPath = docRef.path

            val payload = mapOf(
                "authorId" to uid,
                "authorUsername" to profile.username,
                "authorDisplayName" to profile.displayName,
                "authorAvatarPreset" to profile.avatarPreset,
                "authorAvatarData" to profile.avatarData?.takeIf { it.isNotBlank() },
                "caption" to cleanCaption,
                "templateId" to template.id,
                "templateTitle" to template.title,
                "headlineOverlay" to cleanHeadline,
                "accentColorHex" to template.accentHex,
                "videoUrl" to videoUrl?.trim()?.takeIf { it.isNotBlank() }?.take(1000),
                "localVideoPath" to localVideoPath?.trim()?.takeIf { it.isNotBlank() }?.take(500),
                "posterPreset" to template.posterPreset,
                "soundtrackTitle" to cleanSoundtrack,
                "durationSec" to cleanDuration,
                "visibility" to "public",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(docRef, payload)
            batch.update(
                db.collection("public_profiles").document(uid),
                mapOf(
                    "postsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(uid: String, video: VideoPost, currentlyLiked: Boolean): Result<Unit> {
        val path = "videos/${video.id}"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "User mismatch" }
            require(video.id.isNotBlank()) { "Video ID required" }

            val delta = if (currentlyLiked) {
                if (video.likesCount > 0L) -1L else 0L
            } else {
                1L
            }

            val likeRef = db.collection("users").document(uid)
                .collection("liked_videos").document(video.id)
            val videoRef = db.collection("videos").document(video.id)

            val batch = db.batch()
            if (currentlyLiked) {
                batch.delete(likeRef)
            } else {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (delta != 0L) {
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(delta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(uid: String, videoId: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "User mismatch" }
            require(videoId.isNotBlank()) { "Video ID required" }
            db.collection("videos").document(videoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeComments(uid: String, videoId: String): Flow<List<VideoComment>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "User ID mismatch" }
        val path = "videos/$videoId/comments"
        emitAll(
            guardedFlow(
                path = path,
                operationType = OperationType.LIST,
                uid = uid,
                upstream = db.collection("videos").document(videoId).collection("comments")
                    .whereEqualTo("videoId", videoId)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(VideoComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    suspend fun addComment(profile: PublicProfile, videoId: String, text: String): Result<Unit> {
        val path = "videos/$videoId/comments"
        return try {
            val uid = requireUserId()
            check(uid == profile.userId) { "Profile mismatch" }
            val cleanText = text.trim()
            require(cleanText.length in 1..300) { "Comment must be 1-300 characters." }

            val commentRef = db.collection("videos").document(videoId).collection("comments").document()
            val videoRef = db.collection("videos").document(videoId)

            val batch = db.batch()
            batch.set(
                commentRef,
                mapOf(
                    "videoId" to videoId,
                    "authorId" to uid,
                    "authorUsername" to profile.username,
                    "authorAvatarPreset" to profile.avatarPreset,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                videoRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "User ID mismatch" }
        val path = "conversations"
        emitAll(
            guardedFlow(
                path = path,
                operationType = OperationType.LIST,
                uid = uid,
                upstream = db.collection("conversations")
                    .whereArrayContains("participantIds", uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
                    }
            )
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<DirectMessage>> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid) { "User ID mismatch" }
        val path = "conversations/$conversationId/messages"
        emitAll(
            guardedFlow(
                path = path,
                operationType = OperationType.LIST,
                uid = uid,
                upstream = db.collection("conversations").document(conversationId).collection("messages")
                    .whereArrayContains("participantIds", uid)
                    .snapshots()
                    .map { snapshot ->
                        snapshot.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            .sortedBy { it.createdAt ?: Timestamp.now() }
                    }
            )
        )
    }

    fun buildConversationId(uidA: String, uidB: String): String {
        return if (uidA == uidB) {
            "${uidA}_${uidB}"
        } else {
            val sorted = listOf(uidA, uidB).sorted()
            "${sorted[0]}_${sorted[1]}"
        }
    }

    suspend fun getOrCreateConversation(
        myProfile: PublicProfile,
        otherProfile: PublicProfile
    ): Result<String> {
        val uid = myProfile.userId
        val convoId = buildConversationId(uid, otherProfile.userId)
        val path = "conversations/$convoId"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "User mismatch" }

            val convoRef = db.collection("conversations").document(convoId)
            val snap = convoRef.get().await()
            if (!snap.exists()) {
                val participants = if (uid == otherProfile.userId) {
                    listOf(uid)
                } else {
                    listOf(uid, otherProfile.userId).sorted()
                }
                val names = if (uid == otherProfile.userId) {
                    mapOf(uid to "${myProfile.displayName} (Saved)")
                } else {
                    mapOf(uid to myProfile.displayName, otherProfile.userId to otherProfile.displayName)
                }
                val usernames = if (uid == otherProfile.userId) {
                    mapOf(uid to myProfile.username)
                } else {
                    mapOf(uid to myProfile.username, otherProfile.userId to otherProfile.username)
                }
                val payload = mapOf(
                    "participantIds" to participants,
                    "participantNames" to names,
                    "participantUsernames" to usernames,
                    "lastMessageText" to "",
                    "lastMessageSenderId" to "",
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                convoRef.set(payload).await()
            }
            Result.success(convoId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        participantIds: List<String>,
        participantNames: Map<String, String>,
        participantUsernames: Map<String, String>,
        text: String,
        sharedVideoId: String? = null,
        sharedVideoCaption: String? = null
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            require(uid in participantIds) { "Sender must be a participant" }
            val cleanText = text.trim()
            require(cleanText.length in 1..1000) { "Message must be 1-1000 characters." }

            val convoRef = db.collection("conversations").document(conversationId)
            val msgRef = convoRef.collection("messages").document()

            val msgPayload = mapOf(
                "conversationId" to conversationId,
                "senderId" to uid,
                "participantIds" to participantIds,
                "text" to cleanText,
                "sharedVideoId" to sharedVideoId?.takeIf { it.isNotBlank() },
                "sharedVideoCaption" to sharedVideoCaption?.take(280)?.takeIf { it.isNotBlank() },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val previewText = if (sharedVideoId != null) {
                "Shared a reel: $cleanText".take(500)
            } else {
                cleanText.take(500)
            }

            val convoUpdate = mapOf(
                "lastMessageText" to previewText,
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "participantNames" to participantNames,
                "participantUsernames" to participantUsernames,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convoRef, convoUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
