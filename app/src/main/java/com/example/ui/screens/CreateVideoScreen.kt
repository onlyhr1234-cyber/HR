package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.HrTemplates
import com.example.data.model.PublicProfile
import com.example.data.model.VideoPost
import com.example.data.model.VideoTemplate
import com.example.ui.components.TemplateReelStage
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanSecondary
import com.example.util.MediaUtils
import kotlinx.coroutines.launch

@Composable
fun CreateVideoScreen(
    myProfile: PublicProfile?,
    isBusy: Boolean,
    onPublishVideo: (
        profile: PublicProfile,
        caption: String,
        headlineOverlay: String,
        template: VideoTemplate,
        soundtrackTitle: String,
        durationSec: Long,
        localVideoPath: String?,
        videoUrl: String?
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTemplate by remember { mutableStateOf(HrTemplates.all.first()) }
    var headlineOverlay by remember { mutableStateOf(selectedTemplate.defaultHeadline) }
    var caption by remember { mutableStateOf("") }
    var soundtrackTitle by remember { mutableStateOf(selectedTemplate.soundtrackTitle) }
    var durationSec by remember { mutableLongStateOf(selectedTemplate.defaultDurationSec) }
    var localVideoPath by remember { mutableStateOf<String?>(null) }
    var isImportingVideo by remember { mutableStateOf(false) }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isImportingVideo = true
            scope.launch {
                val result = MediaUtils.copyVideoToAppStorage(context, uri)
                isImportingVideo = false
                if (result != null) {
                    localVideoPath = result.localPath
                    durationSec = result.durationSec
                }
            }
        }
    }

    val previewPost = remember(
        myProfile,
        caption,
        headlineOverlay,
        selectedTemplate,
        soundtrackTitle,
        durationSec,
        localVideoPath
    ) {
        VideoPost(
            id = "preview",
            authorId = myProfile?.userId ?: "",
            authorUsername = myProfile?.username ?: "you",
            authorDisplayName = myProfile?.displayName ?: "You",
            authorAvatarPreset = myProfile?.avatarPreset ?: "crimson",
            caption = caption.ifBlank { "Your caption will appear here…" },
            templateId = selectedTemplate.id,
            templateTitle = selectedTemplate.title,
            headlineOverlay = headlineOverlay,
            accentColorHex = selectedTemplate.accentHex,
            localVideoPath = localVideoPath,
            posterPreset = selectedTemplate.posterPreset,
            soundtrackTitle = soundtrackTitle,
            durationSec = durationSec
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "HR Studio",
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Text(
                        text = "Choose a template or attach a device video",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = selectedTemplate.accentColor.copy(alpha = 0.16f),
                    modifier = Modifier.border(
                        1.dp,
                        selectedTemplate.accentColor.copy(alpha = 0.5f),
                        RoundedCornerShape(50)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = selectedTemplate.accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = selectedTemplate.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Live 9:16 Template Stage Preview + Video Picker Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(156.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            1.5.dp,
                            selectedTemplate.accentColor.copy(alpha = 0.65f),
                            RoundedCornerShape(20.dp)
                        )
                ) {
                    TemplateReelStage(
                        video = previewPost,
                        isActive = true,
                        showPlayControls = false,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Media Source",
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        enabled = !isImportingVideo && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pick_video_button")
                    ) {
                        if (isImportingVideo) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Default.VideoLibrary,
                                contentDescription = null,
                                tint = CyanSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = if (localVideoPath != null) "Replace Clip" else stringResource(R.string.create_pick_video),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (localVideoPath != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CyanSecondary.copy(alpha = 0.14f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = CyanSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Clip attached (${durationSec}s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { localVideoPath = null },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove attached video",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "No device video attached — publishes as an animated ${selectedTemplate.title} template reel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "Duration",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15L, 30L, 60L).forEach { sec ->
                            FilterChip(
                                selected = durationSec == sec,
                                onClick = { durationSec = sec },
                                label = { Text("${sec}s") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonPrimary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }

            // Template Carousel
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Video Templates",
                    style = MaterialTheme.typography.titleMedium
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    items(HrTemplates.all, key = { it.id }) { template ->
                        val isSelected = template.id == selectedTemplate.id
                        Box(
                            modifier = Modifier
                                .width(116.dp)
                                .height(148.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) template.accentColor else MaterialTheme.colorScheme.outline,
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clickable {
                                    selectedTemplate = template
                                    headlineOverlay = template.defaultHeadline
                                    soundtrackTitle = template.soundtrackTitle
                                    if (localVideoPath == null) {
                                        durationSec = template.defaultDurationSec
                                    }
                                }
                                .testTag("template_card_${template.id}")
                        ) {
                            Image(
                                painter = painterResource(id = template.artworkRes),
                                contentDescription = template.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = template.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = template.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFCBD5E1),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Template Headline Overlay
            OutlinedTextField(
                value = headlineOverlay,
                onValueChange = { if (it.length <= 80) headlineOverlay = it },
                label = { Text("On-Screen Template Headline") },
                placeholder = { Text("e.g. NIGHT WALK 01") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_headline_input")
            )

            // Caption
            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 280) caption = it },
                label = { Text("Caption (${caption.length}/280)") },
                placeholder = { Text("Tell the story behind your reel…") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_caption_input")
            )

            // Soundtrack Mood
            OutlinedTextField(
                value = soundtrackTitle,
                onValueChange = { if (it.length <= 80) soundtrackTitle = it },
                label = { Text("Soundtrack / Audio Label") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Publish Button
            Button(
                onClick = {
                    val profile = myProfile ?: return@Button
                    val finalCaption = caption.trim()
                    if (finalCaption.isNotEmpty()) {
                        onPublishVideo(
                            profile,
                            finalCaption,
                            headlineOverlay,
                            selectedTemplate,
                            soundtrackTitle,
                            durationSec,
                            localVideoPath,
                            null
                        )
                    }
                },
                enabled = myProfile != null && caption.trim().isNotEmpty() && !isBusy && !isImportingVideo,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CrimsonPrimary,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_reel_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                    Spacer(modifier = Modifier.size(10.dp))
                    Text("Publishing…")
                } else {
                    Text(
                        text = stringResource(R.string.create_publish),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
