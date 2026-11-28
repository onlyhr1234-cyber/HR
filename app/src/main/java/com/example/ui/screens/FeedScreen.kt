package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random
import com.example.R
import com.example.data.model.HrTemplates
import com.example.data.model.PublicProfile
import com.example.data.model.UiState
import com.example.data.model.VideoPost
import com.example.ui.components.CommentsSheet
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.ShareReelSheet
import com.example.ui.components.SoundtrackBadge
import com.example.ui.components.TemplateReelStage
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.CyanSecondary

@Composable
fun FeedScreen(
    currentUserId: String,
    videosState: UiState<List<VideoPost>>,
    likedVideoIds: Set<String>,
    myProfile: PublicProfile?,
    allProfiles: List<PublicProfile>,
    onToggleLike: (VideoPost) -> Unit,
    onDoubleTapLike: (VideoPost) -> Unit,
    onAddComment: (VideoPost, String) -> Unit,
    onShareToDm: (PublicProfile, VideoPost, String) -> Unit,
    onOpenCreatorProfile: (String) -> Unit,
    onNavigateToCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(0) } // 0 = For You, 1 = Templates
    var activeCommentsVideo by remember { mutableStateOf<VideoPost?>(null) }
    var activeShareVideo by remember { mutableStateOf<VideoPost?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0F))
    ) {
        when (videosState) {
            is UiState.Loading -> {
                CircularProgressIndicator(
                    color = CrimsonPrimary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Couldn't load feed",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White
                    )
                    Text(
                        text = videosState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF9AA0B4),
                        textAlign = TextAlign.Center
                    )
                }
            }

            is UiState.Success -> {
                val filteredVideos = remember(videosState.data, selectedFilter) {
                    if (selectedFilter == 0) {
                        videosState.data
                    } else {
                        videosState.data.filter { it.templateId != "raw_clip" }
                    }
                }

                if (filteredVideos.isEmpty()) {
                    FeedEmptyState(
                        isTemplateFilter = selectedFilter == 1,
                        onShowAll = { selectedFilter = 0 },
                        onNavigateToCreate = onNavigateToCreate,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val pagerState = rememberPagerState(pageCount = { filteredVideos.size })
                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = 1,
                        key = { index -> filteredVideos[index].id },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("feed_vertical_pager")
                    ) { page ->
                        val video = filteredVideos[page]
                        val isLiked = likedVideoIds.contains(video.id)
                        VideoFeedItem(
                            video = video,
                            isActive = pagerState.currentPage == page,
                            isLiked = isLiked,
                            onToggleLike = { onToggleLike(video) },
                            onDoubleTapLike = { onDoubleTapLike(video) },
                            onOpenComments = { activeCommentsVideo = video },
                            onOpenShare = { activeShareVideo = video },
                            onOpenCreator = { onOpenCreatorProfile(video.authorId) }
                        )
                    }
                }
            }
        }

        // Top Floating Filter Bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(50))
                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(50))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeedFilterPill(
                label = stringResource(R.string.feed_tab_all),
                selected = selectedFilter == 0,
                onClick = { selectedFilter = 0 },
                modifier = Modifier.testTag("feed_tab_for_you")
            )
            FeedFilterPill(
                label = stringResource(R.string.feed_tab_templates),
                selected = selectedFilter == 1,
                onClick = { selectedFilter = 1 },
                modifier = Modifier.testTag("feed_tab_templates")
            )
        }
    }

    activeCommentsVideo?.let { video ->
        CommentsSheet(
            video = video,
            currentUserId = currentUserId,
            myProfile = myProfile,
            onAddComment = { text -> onAddComment(video, text) },
            onDismiss = { activeCommentsVideo = null }
        )
    }

    activeShareVideo?.let { video ->
        ShareReelSheet(
            video = video,
            profiles = allProfiles,
            currentUserId = currentUserId,
            onSendToProfile = { target, note ->
                onShareToDm(target, video, note)
                activeShareVideo = null
            },
            onDismiss = { activeShareVideo = null }
        )
    }
}

@Composable
private fun FeedFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) CrimsonPrimary else Color.Transparent,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.78f),
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp)
        )
    }
}

private data class HeartBurst(
    val id: Long,
    val offset: Offset,
    val rotation: Float
)

@Composable
private fun VideoFeedItem(
    video: VideoPost,
    isActive: Boolean,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onDoubleTapLike: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenShare: () -> Unit,
    onOpenCreator: () -> Unit
) {
    val template = remember(video.templateId) { HrTemplates.findById(video.templateId) }
    val heartBursts = remember(video.id) { mutableStateListOf<HeartBurst>() }
    var nextBurstId by remember(video.id) { mutableLongStateOf(0L) }

    Box(modifier = Modifier.fillMaxSize()) {
        TemplateReelStage(
            video = video,
            isActive = isActive,
            onDoubleTap = { tapOffset ->
                val burstId = nextBurstId++
                val tilt = Random.nextFloat() * 28f - 14f
                heartBursts.add(HeartBurst(id = burstId, offset = tapOffset, rotation = tilt))
                onDoubleTapLike()
            },
            modifier = Modifier.fillMaxSize()
        )

        // Floating double-tap heart burst overlays
        heartBursts.forEach { burst ->
            androidx.compose.runtime.key(burst.id) {
                DoubleTapHeartBurst(
                    burst = burst,
                    onFinished = { heartBursts.remove(burst) }
                )
            }
        }

        // Bottom metadata & right vertical action rail
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, bottom = 20.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left editorial creator info
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.clickable(onClick = onOpenCreator)
                ) {
                    Text(
                        text = "@${video.authorUsername}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = template.accentColor.copy(alpha = 0.24f),
                        modifier = Modifier.border(
                            1.dp,
                            template.accentColor.copy(alpha = 0.65f),
                            RoundedCornerShape(6.dp)
                        )
                    ) {
                        Text(
                            text = "${video.templateTitle} • ${video.durationSec}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = video.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                SoundtrackBadge(
                    soundtrackTitle = video.soundtrackTitle,
                    accentColor = template.accentColor
                )
            }

            // Right action rail (48dp+ interactive touch targets)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clickable(onClick = onOpenCreator)
                        .testTag("feed_creator_avatar_${video.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    ProfileAvatar(
                        displayName = video.authorDisplayName,
                        avatarPreset = video.authorAvatarPreset,
                        avatarData = video.authorAvatarData,
                        size = 48.dp,
                        borderColor = CrimsonPrimary
                    )
                }

                val heartScale by animateFloatAsState(
                    targetValue = if (isLiked) 1.15f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "railHeartScale"
                )

                FeedRailButton(
                    icon = if (isLiked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    count = video.likesCount,
                    tint = if (isLiked) CrimsonPrimary else Color.White,
                    contentDescription = "Like reel",
                    onClick = onToggleLike,
                    iconModifier = Modifier.graphicsLayer(scaleX = heartScale, scaleY = heartScale),
                    modifier = Modifier.testTag("feed_like_button_${video.id}")
                )

                FeedRailButton(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    count = video.commentsCount,
                    tint = Color.White,
                    contentDescription = "Open comments",
                    onClick = onOpenComments,
                    modifier = Modifier.testTag("feed_comment_button_${video.id}")
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onOpenShare,
                        modifier = Modifier
                            .size(48.dp)
                            .background(Color.Black.copy(alpha = 0.35f), CircleShape)
                            .testTag("feed_share_dm_button_${video.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send via DM",
                            tint = CyanSecondary
                        )
                    }
                    Text(
                        text = "DM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun DoubleTapHeartBurst(
    burst: HeartBurst,
    onFinished: () -> Unit
) {
    val density = LocalDensity.current
    val heartBoxSizeDp = 120.dp
    val halfHeartPx = with(density) { (heartBoxSizeDp / 2).toPx() }
    val floatDistancePx = with(density) { 52.dp.toPx() }

    val scale = remember { Animatable(0.35f) }
    val alpha = remember { Animatable(0f) }
    val riseOffset = remember { Animatable(0f) }

    LaunchedEffect(burst.id) {
        coroutineScope {
            launch {
                alpha.animateTo(1f, animationSpec = tween(durationMillis = 90))
            }
            launch {
                scale.animateTo(
                    targetValue = 1.15f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                delay(180)
                riseOffset.animateTo(
                    targetValue = -floatDistancePx,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                )
            }
            launch {
                delay(320)
                alpha.animateTo(0f, animationSpec = tween(durationMillis = 360))
            }
        }
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .offset {
                IntOffset(
                    x = (burst.offset.x - halfHeartPx).roundToInt(),
                    y = (burst.offset.y - halfHeartPx + riseOffset.value).roundToInt()
                )
            }
            .size(heartBoxSizeDp)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
                rotationZ = burst.rotation
            }
            .testTag("double_tap_heart_overlay")
    ) {
        // Soft radial glow behind heart
        Box(
            modifier = Modifier
                .size(104.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            CrimsonPrimary.copy(alpha = 0.52f),
                            Color.Transparent
                        )
                    ),
                    CircleShape
                )
        )
        Icon(
            imageVector = Icons.Default.Favorite,
            contentDescription = "Liked heart animation",
            tint = CrimsonPrimary,
            modifier = Modifier.size(88.dp)
        )
    }
}

@Composable
private fun FeedRailButton(
    icon: ImageVector,
    count: Long,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        IconButton(
            onClick = onClick,
            modifier = modifier
                .size(48.dp)
                .background(Color.Black.copy(alpha = 0.35f), CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = iconModifier.size(26.dp)
            )
        }
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}

@Composable
private fun FeedEmptyState(
    isTemplateFilter: Boolean,
    onShowAll: () -> Unit,
    onNavigateToCreate: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.background(Color(0xFF0A0B0F)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Showcase 3 template preview thumbnails in a staggered collage
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    R.drawable.img_template_cinematic to "Cinema",
                    R.drawable.img_template_kinetic to "Neon Pulse",
                    R.drawable.img_template_editorial to "Editorial"
                ).forEachIndexed { idx, (resId, label) ->
                    Box(
                        modifier = Modifier
                            .size(width = 88.dp, height = if (idx == 1) 136.dp else 112.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .border(
                                1.5.dp,
                                if (idx == 1) CrimsonPrimary else Color.White.copy(alpha = 0.2f),
                                RoundedCornerShape(16.dp)
                            )
                    ) {
                        Image(
                            painter = painterResource(id = resId),
                            contentDescription = label,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 8.dp)
                        )
                    }
                }
            }

            Text(
                text = if (isTemplateFilter) "No Template Reels Yet" else stringResource(R.string.feed_empty_title),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.feed_empty_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFF9AA0B4),
                textAlign = TextAlign.Center
            )

            Button(
                onClick = if (isTemplateFilter) onShowAll else onNavigateToCreate,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                modifier = Modifier.testTag("feed_empty_cta_button")
            ) {
                Icon(
                    imageVector = if (isTemplateFilter) Icons.Default.AutoAwesome else Icons.Default.Add,
                    contentDescription = null
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = if (isTemplateFilter) "View All Reels" else stringResource(R.string.feed_empty_cta),
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
