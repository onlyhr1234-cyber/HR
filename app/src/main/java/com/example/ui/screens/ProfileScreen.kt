package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOutUser
import com.example.data.model.AvatarPresets
import com.example.data.model.HrTemplates
import com.example.data.model.PublicProfile
import com.example.data.model.VideoPost
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.TemplateReelStage
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanSecondary
import com.example.util.MediaUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    profile: PublicProfile?,
    userVideos: List<VideoPost>,
    isOwnProfile: Boolean,
    isBusy: Boolean,
    onBack: (() -> Unit)? = null,
    onUpdateProfile: (username: String, displayName: String, bio: String, avatarPreset: String, avatarData: String?, onDone: () -> Unit) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onMessageCreator: (PublicProfile) -> Unit,
    modifier: Modifier = Modifier
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showEditSheet by remember { mutableStateOf(false) }
    var previewVideo by remember { mutableStateOf<VideoPost?>(null) }

    val totalLikes = remember(userVideos) { userVideos.sumOf { it.likesCount } }
    val userEmail = remember(isOwnProfile) {
        if (isOwnProfile) Firebase.auth.currentUser?.email else null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (profile == null) {
            CircularProgressIndicator(
                color = CrimsonPrimary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                item(span = { GridItemSpan(3) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(if (onBack != null) Modifier.statusBarsPadding() else Modifier)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top action row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (onBack != null) {
                                IconButton(
                                    onClick = onBack,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back"
                                    )
                                }
                            } else {
                                Text(
                                    text = "@${profile.username}",
                                    style = MaterialTheme.typography.titleLarge
                                )
                            }

                            if (isOwnProfile) {
                                IconButton(
                                    onClick = { signOutUser(credentialManager, scope) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("sign_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = stringResource(R.string.profile_sign_out),
                                        tint = CrimsonPrimary
                                    )
                                }
                            }
                        }

                        // Avatar + Badge
                        Box(contentAlignment = Alignment.BottomEnd) {
                            ProfileAvatar(
                                displayName = profile.displayName,
                                avatarPreset = profile.avatarPreset,
                                avatarData = profile.avatarData,
                                size = 96.dp,
                                borderColor = CrimsonPrimary
                            )
                            if (isOwnProfile) {
                                Surface(
                                    shape = CircleShape,
                                    color = CrimsonPrimary,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clickable { showEditSheet = true }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Edit avatar",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = "@${profile.username}",
                                style = MaterialTheme.typography.labelLarge,
                                color = CyanSecondary
                            )
                            if (!userEmail.isNullOrBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (profile.bio.isNotBlank()) {
                            Text(
                                text = profile.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        // Stats Card
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileStatItem(value = userVideos.size.toString(), label = "Reels")
                                ProfileStatItem(value = totalLikes.toString(), label = "Likes")
                                ProfileStatItem(value = profile.followersCount.toString(), label = "Followers")
                            }
                        }

                        // Primary Profile CTA
                        if (isOwnProfile) {
                            OutlinedButton(
                                onClick = { showEditSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("edit_profile_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(stringResource(R.string.profile_edit))
                            }
                        } else {
                            Button(
                                onClick = { onMessageCreator(profile) },
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_message_button")
                            ) {
                                Icon(Icons.Default.ChatBubble, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(8.dp))
                                Text("Message @${profile.username}")
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.Start
                        ) {
                            Text(
                                text = "Posted Reels (${userVideos.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                if (userVideos.isEmpty()) {
                    item(span = { GridItemSpan(3) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isOwnProfile) "Your published reels will appear here." else "No reels published yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(userVideos, key = { it.id }) { video ->
                        val template = remember(video.templateId) { HrTemplates.findById(video.templateId) }
                        Box(
                            modifier = Modifier
                                .aspectRatio(9f / 14f)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { previewVideo = video }
                                .testTag("profile_reel_tile_${video.id}")
                        ) {
                            TemplateReelStage(
                                video = video,
                                isActive = false,
                                showPlayControls = false,
                                modifier = Modifier.fillMaxSize()
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${video.likesCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = template.accentColor.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                            ) {
                                Text(
                                    text = video.templateTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditSheet && profile != null) {
        EditProfileSheet(
            profile = profile,
            isBusy = isBusy,
            onSave = { username, displayName, bio, preset, avatarData ->
                onUpdateProfile(username, displayName, bio, preset, avatarData) {
                    showEditSheet = false
                }
            },
            onDismiss = { showEditSheet = false }
        )
    }

    previewVideo?.let { video ->
        Dialog(
            onDismissRequest = { previewVideo = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                TemplateReelStage(
                    video = video,
                    isActive = true,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { previewVideo = null },
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.55f), CircleShape)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close reel", tint = Color.White)
                    }
                    if (isOwnProfile) {
                        IconButton(
                            onClick = {
                                onDeleteVideo(video.id)
                                previewVideo = null
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .background(CrimsonPrimary.copy(alpha = 0.85f), CircleShape)
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete reel", tint = Color.White)
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "@${video.authorUsername}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = video.caption,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileSheet(
    profile: PublicProfile,
    isBusy: Boolean,
    onSave: (username: String, displayName: String, bio: String, avatarPreset: String, avatarData: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var username by remember(profile.username) { mutableStateOf(profile.username) }
    var displayName by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var bio by remember(profile.bio) { mutableStateOf(profile.bio) }
    var avatarPreset by remember(profile.avatarPreset) { mutableStateOf(profile.avatarPreset) }
    var avatarData by remember(profile.avatarData) { mutableStateOf(profile.avatarData) }
    var isProcessingPhoto by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val compressed = MediaUtils.compressImageUriToDataUrl(context, uri)
                isProcessingPhoto = false
                if (compressed != null) {
                    avatarData = compressed
                }
            }
        }
    }

    val cleanHandle = username.trim().lowercase()
    val isUsernameValid = cleanHandle.length in 3..30 && cleanHandle.matches(Regex("^[a-zA-Z0-9_.]+$"))
    val isDisplayNameValid = displayName.trim().length in 1..50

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Customize Profile",
                style = MaterialTheme.typography.titleLarge
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ProfileAvatar(
                    displayName = displayName.ifBlank { profile.displayName },
                    avatarPreset = avatarPreset,
                    avatarData = avatarData,
                    size = 68.dp,
                    borderColor = CrimsonPrimary
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isProcessingPhoto && !isBusy,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("pick_profile_photo_button")
                    ) {
                        if (isProcessingPhoto) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Choose Photo")
                    }
                    if (!avatarData.isNullOrBlank()) {
                        Text(
                            text = "Use gradient preset instead",
                            style = MaterialTheme.typography.labelSmall,
                            color = CrimsonPrimary,
                            modifier = Modifier.clickable { avatarData = "" }
                        )
                    }
                }
            }

            // Avatar Color Presets
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AvatarPresets.options.forEach { (presetKey, colors) ->
                    val selected = avatarPreset == presetKey && avatarData.isNullOrBlank()
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(colors.first, colors.second)))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) Color.White else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable {
                                avatarPreset = presetKey
                                avatarData = ""
                            }
                    )
                }
            }

            OutlinedTextField(
                value = username,
                onValueChange = { if (it.length <= 30) username = it },
                label = { Text("Username (@handle)") },
                isError = !isUsernameValid,
                supportingText = {
                    if (!isUsernameValid) Text("3-30 chars: letters, numbers, dots, underscores")
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_username_input")
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 50) displayName = it },
                label = { Text("Display Name") },
                isError = !isDisplayNameValid,
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_display_name_input")
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { if (it.length <= 160) bio = it },
                label = { Text("Bio (${bio.length}/160)") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_bio_input")
            )

            Button(
                onClick = {
                    onSave(cleanHandle, displayName.trim(), bio.trim(), avatarPreset, avatarData)
                },
                enabled = isUsernameValid && isDisplayNameValid && !isBusy && !isProcessingPhoto,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_profile_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Save Profile", style = MaterialTheme.typography.titleMedium)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
