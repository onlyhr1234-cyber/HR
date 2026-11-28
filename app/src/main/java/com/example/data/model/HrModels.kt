package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarData: String? = null,
    val avatarPreset: String = "crimson",
    val visibility: String = "public",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val postsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarPreset: String = "crimson",
    val authorAvatarData: String? = null,
    val caption: String = "",
    val templateId: String = "neon_pulse",
    val templateTitle: String = "Neon Pulse",
    val headlineOverlay: String = "",
    val accentColorHex: String = "#FF385C",
    val videoUrl: String? = null,
    val localVideoPath: String? = null,
    val posterPreset: String = "kinetic",
    val soundtrackTitle: String = "Midnight Synth 124 BPM",
    val durationSec: Long = 15L,
    val visibility: String = "public",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorAvatarPreset: String = "crimson",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantUsernames: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    val sharedVideoId: String? = null,
    val sharedVideoCaption: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class VideoTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultHeadline: String,
    val accentHex: String,
    val accentColor: Color,
    val secondaryColor: Color,
    val posterPreset: String,
    val soundtrackTitle: String,
    val defaultDurationSec: Long,
    val artworkRes: Int
)

object HrTemplates {
    val all = listOf(
        VideoTemplate(
            id = "neon_pulse",
            title = "Neon Pulse",
            subtitle = "Kinetic light waves + bold title drop",
            defaultHeadline = "AFTER HOURS",
            accentHex = "#FF385C",
            accentColor = Color(0xFFFF385C),
            secondaryColor = Color(0xFF00E5C3),
            posterPreset = "kinetic",
            soundtrackTitle = "Midnight Synth • 124 BPM",
            defaultDurationSec = 15L,
            artworkRes = R.drawable.img_template_kinetic
        ),
        VideoTemplate(
            id = "cinema_frame",
            title = "Cinema Frame",
            subtitle = "Anamorphic 2.39:1 letterbox & film grain",
            defaultHeadline = "NIGHT REEL 01",
            accentHex = "#00E5C3",
            accentColor = Color(0xFF00E5C3),
            secondaryColor = Color(0xFF8B5CF6),
            posterPreset = "cinematic",
            soundtrackTitle = "Tokyo Rain • Lo-Fi Tape",
            defaultDurationSec = 24L,
            artworkRes = R.drawable.img_template_cinematic
        ),
        VideoTemplate(
            id = "minimal_editorial",
            title = "Editorial",
            subtitle = "Crisp architectural daylight card",
            defaultHeadline = "DAILY LOOKBOOK",
            accentHex = "#FFB800",
            accentColor = Color(0xFFFFB800),
            secondaryColor = Color(0xFFFF385C),
            posterPreset = "editorial",
            soundtrackTitle = "Sunlit Rhodes • 96 BPM",
            defaultDurationSec = 15L,
            artworkRes = R.drawable.img_template_editorial
        ),
        VideoTemplate(
            id = "beat_drop",
            title = "Beat Drop",
            subtitle = "High-energy equalizer & flash cut",
            defaultHeadline = "ON STAGE NOW",
            accentHex = "#8B5CF6",
            accentColor = Color(0xFF8B5CF6),
            secondaryColor = Color(0xFFFF385C),
            posterPreset = "kinetic",
            soundtrackTitle = "Hyperdrive Bass • 140 BPM",
            defaultDurationSec = 12L,
            artworkRes = R.drawable.img_template_kinetic
        ),
        VideoTemplate(
            id = "vlogger_split",
            title = "Vlogger Cut",
            subtitle = "Dual-tone story banner & lower-third",
            defaultHeadline = "BTS STUDIO",
            accentHex = "#FF385C",
            accentColor = Color(0xFFFF385C),
            secondaryColor = Color(0xFFFFB800),
            posterPreset = "cinematic",
            soundtrackTitle = "Warm Analog • 108 BPM",
            defaultDurationSec = 30L,
            artworkRes = R.drawable.img_template_cinematic
        ),
        VideoTemplate(
            id = "raw_clip",
            title = "Raw Clip",
            subtitle = "Pure full-bleed video with clean badge",
            defaultHeadline = "",
            accentHex = "#00E5C3",
            accentColor = Color(0xFF00E5C3),
            secondaryColor = Color(0xFF38BDF8),
            posterPreset = "custom",
            soundtrackTitle = "Original Audio",
            defaultDurationSec = 15L,
            artworkRes = R.drawable.img_template_editorial
        )
    )

    fun findById(id: String): VideoTemplate = all.firstOrNull { it.id == id } ?: all.first()
}

object AvatarPresets {
    val options = listOf(
        "crimson" to Pair(Color(0xFFFF385C), Color(0xFF8B5CF6)),
        "cyan" to Pair(Color(0xFF00E5C3), Color(0xFF2563EB)),
        "gold" to Pair(Color(0xFFFFB800), Color(0xFFFF385C)),
        "violet" to Pair(Color(0xFF8B5CF6), Color(0xFF00E5C3)),
        "obsidian" to Pair(Color(0xFF334155), Color(0xFF0F172A))
    )

    fun colorsFor(preset: String): Pair<Color, Color> =
        options.firstOrNull { it.first == preset }?.second ?: options.first().second
}
