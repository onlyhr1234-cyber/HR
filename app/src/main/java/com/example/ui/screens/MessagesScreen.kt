package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.ui.components.ProfileAvatar
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanSecondary
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun MessagesScreen(
    currentUserId: String,
    myProfile: PublicProfile?,
    conversationsState: UiState<List<Conversation>>,
    allProfilesState: UiState<List<PublicProfile>>,
    onOpenConversation: (Conversation) -> Unit,
    onStartChatWithProfile: (PublicProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewChatSheet by remember { mutableStateOf(false) }
    val allProfiles = (allProfilesState as? UiState.Success)?.data ?: emptyList()
    val profileById = remember(allProfiles) { allProfiles.associateBy { it.userId } }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.messages_title),
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Real-time private conversations",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = CyanSecondary.copy(alpha = 0.14f),
                    modifier = Modifier.border(
                        1.dp,
                        CyanSecondary.copy(alpha = 0.45f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = CyanSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            when (conversationsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CrimsonPrimary)
                    }
                }

                is UiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = conversationsState.message,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is UiState.Success -> {
                    if (conversationsState.data.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(72.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ChatBubbleOutline,
                                            contentDescription = null,
                                            tint = CyanSecondary,
                                            modifier = Modifier.size(34.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = stringResource(R.string.messages_empty_title),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = stringResource(R.string.messages_empty_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { showNewChatSheet = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("empty_new_chat_button")
                                ) {
                                    Icon(Icons.Default.AddComment, contentDescription = null)
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(stringResource(R.string.messages_new_chat))
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("conversations_list"),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(conversationsState.data, key = { it.id }) { convo ->
                                val otherUid = convo.participantIds.firstOrNull { it != currentUserId }
                                    ?: currentUserId
                                val otherProfile = profileById[otherUid]
                                val isSelf = convo.participantIds.size == 1 && otherUid == currentUserId
                                val displayName = otherProfile?.displayName?.let {
                                    if (isSelf) "$it (Saved Notes)" else it
                                } ?: convo.participantNames[otherUid] ?: "HR Creator"
                                val username = otherProfile?.username
                                    ?: convo.participantUsernames[otherUid]
                                    ?: "creator"

                                ConversationRow(
                                    conversation = convo,
                                    displayName = displayName,
                                    username = username,
                                    avatarPreset = otherProfile?.avatarPreset ?: "cyan",
                                    avatarData = otherProfile?.avatarData,
                                    currentUserId = currentUserId,
                                    onClick = { onOpenConversation(convo) }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showNewChatSheet = true },
            containerColor = CrimsonPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("new_chat_fab")
        ) {
            Icon(
                imageVector = Icons.Default.AddComment,
                contentDescription = stringResource(R.string.messages_new_chat)
            )
        }
    }

    if (showNewChatSheet && myProfile != null) {
        NewChatSheet(
            currentUserId = currentUserId,
            profiles = allProfiles,
            onSelectProfile = { target ->
                showNewChatSheet = false
                onStartChatWithProfile(target)
            },
            onDismiss = { showNewChatSheet = false }
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    displayName: String,
    username: String,
    avatarPreset: String,
    avatarData: String?,
    currentUserId: String,
    onClick: () -> Unit
) {
    val timeText = remember(conversation.lastMessageAt) {
        conversation.lastMessageAt?.toDate()?.let { date ->
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        } ?: ""
    }
    val prefix = if (conversation.lastMessageSenderId == currentUserId && conversation.lastMessageText.isNotBlank()) {
        "You: "
    } else {
        ""
    }
    val preview = if (conversation.lastMessageText.isBlank()) {
        "Tap to start chatting…"
    } else {
        "$prefix${conversation.lastMessageText}"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_row_${conversation.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProfileAvatar(
                displayName = displayName,
                avatarPreset = avatarPreset,
                avatarData = avatarData,
                size = 50.dp
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (timeText.isNotBlank()) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "@$username",
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanSecondary
                )
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewChatSheet(
    currentUserId: String,
    profiles: List<PublicProfile>,
    onSelectProfile: (PublicProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }

    val filtered = remember(profiles, searchQuery, currentUserId) {
        val q = searchQuery.trim().lowercase()
        profiles
            .sortedBy { if (it.userId == currentUserId) 1 else 0 }
            .filter {
                q.isEmpty() ||
                    it.username.lowercase().contains(q) ||
                    it.displayName.lowercase().contains(q)
            }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Start a Private Message",
                style = MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Search by @username or name…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_chat_search_input")
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.userId }) { profile ->
                    val isSelf = profile.userId == currentUserId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectProfile(profile) }
                            .testTag("pick_dm_user_${profile.userId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ProfileAvatar(
                                displayName = profile.displayName,
                                avatarPreset = profile.avatarPreset,
                                avatarData = profile.avatarData,
                                size = 44.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSelf) "${profile.displayName} (Saved Notes)" else profile.displayName,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "@${profile.username}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = CyanSecondary
                                )
                            }
                            Text(
                                text = "Chat",
                                style = MaterialTheme.typography.labelLarge,
                                color = CrimsonPrimary
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
