package com.vplay.player.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Tracks
import com.vplay.player.ui.theme.Amber
import com.vplay.player.ui.theme.InkElevated
import com.vplay.player.ui.theme.InkOutline
import com.vplay.player.ui.theme.Mint
import com.vplay.player.ui.theme.TextMuted
import com.vplay.player.ui.theme.TextPrimary
import com.vplay.player.ui.theme.TextSecondary
import com.vplay.player.util.formatSpeed

private val SHEET_SPEEDS = listOf(
    0.25f to "Quarter speed",
    0.5f to "Half speed",
    0.75f to "Slightly slow",
    1f to "Normal",
    1.25f to "Slightly fast",
    1.5f to "Fast",
    1.75f to "Very fast",
    2f to "Double speed",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerSheet(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = InkElevated,
        contentColor = TextPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = InkOutline) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 30.dp),
            content = { content() },
        )
    }
}

@Composable
private fun SheetTitle(title: String, subtitle: String? = null) {
    Text(title, color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
    if (subtitle != null) {
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        color = TextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(top = 12.dp, bottom = 6.dp, start = 2.dp),
    )
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Mint.copy(alpha = 0.14f) else Color.Transparent,
        contentColor = if (enabled) TextPrimary else TextMuted,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    !enabled -> TextMuted
                    selected -> Mint
                    else -> TextSecondary
                },
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = when {
                        !enabled -> TextMuted
                        selected -> Mint
                        else -> TextPrimary
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Text(
                        text = if (!enabled) "Not supported on this device" else subtitle,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Mint, modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
fun PlayerSpeedSheet(
    currentSpeed: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    PlayerSheet(onDismiss = onDismiss) {
        SheetTitle("Playback speed", "Long-press anywhere on the video for a 2× speed boost")
        SHEET_SPEEDS.forEach { (speed, description) ->
            val selected = kotlin.math.abs(currentSpeed - speed) < 0.001f
            Surface(
                onClick = { onSelect(speed) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) Mint.copy(alpha = 0.14f) else Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = formatSpeed(speed),
                            color = if (selected) Mint else TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(text = description, color = TextSecondary, fontSize = 12.sp)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Mint, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun PlayerTracksSheet(
    tracks: Tracks?,
    onSelectAudio: (groupIndex: Int, trackIndex: Int) -> Unit,
    onSelectText: (groupIndex: Int, trackIndex: Int) -> Unit,
    onDisableText: () -> Unit,
    onOpenSubtitleFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val aGroups = remember(tracks) { audioGroups(tracks) }
    val tGroups = remember(tracks) { textGroups(tracks) }
    val aRows = remember(tracks) { buildAudioRows(aGroups) }
    val tRows = remember(tracks) { buildTextRows(tGroups) }
    val aKeys = remember(tracks) {
        buildList { aGroups.forEachIndexed { gi, g -> repeat(g.length) { ti -> add(gi to ti) } } }
    }
    val tKeys = remember(tracks) {
        buildList { tGroups.forEachIndexed { gi, g -> repeat(g.length) { ti -> add(gi to ti) } } }
    }
    val anyTextSelected = tGroups.any { it.isSelected }

    PlayerSheet(onDismiss = onDismiss) {
        SheetTitle("Audio & subtitles")

        if (aRows.isNotEmpty()) {
            SectionLabel("Audio")
            aRows.forEachIndexed { i, row ->
                val (gi, ti) = aKeys[i]
                SheetRow(
                    icon = Icons.Rounded.Audiotrack,
                    title = row.title,
                    subtitle = row.subtitle,
                    selected = row.selected,
                    enabled = row.supported,
                    onClick = { onSelectAudio(gi, ti) },
                )
            }
        }

        SectionLabel("Subtitles")
        SheetRow(
            icon = Icons.Rounded.SubtitlesOff,
            title = "Off",
            subtitle = "Hide all subtitles",
            selected = !anyTextSelected,
            onClick = onDisableText,
        )
        tRows.forEachIndexed { i, row ->
            val (gi, ti) = tKeys[i]
            SheetRow(
                icon = if (row.selected) Icons.Rounded.Subtitles else Icons.Rounded.ClosedCaption,
                title = row.title,
                subtitle = row.subtitle,
                selected = row.selected,
                enabled = row.supported,
                onClick = { onSelectText(gi, ti) },
            )
        }
        if (tRows.isEmpty()) {
            Text(
                text = "No subtitles found inside this video yet. You can load one from your device.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onOpenSubtitleFile,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = Mint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Open subtitle file", color = Mint, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Supports .srt, .vtt, .ass, .ssa and .ttml files",
            color = TextMuted,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
fun PlayerResizeSheet(
    current: ResizeMode,
    onSelect: (ResizeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    PlayerSheet(onDismiss = onDismiss) {
        SheetTitle("Video size", "Pinch with two fingers to zoom freely at any time")
        ResizeMode.entries.forEach { mode ->
            val selected = mode == current
            Surface(
                onClick = { onSelect(mode) },
                shape = RoundedCornerShape(12.dp),
                color = if (selected) Mint.copy(alpha = 0.14f) else Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AspectRatio,
                        contentDescription = null,
                        tint = if (selected) Mint else TextSecondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            color = if (selected) Mint else TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(text = mode.description, color = TextSecondary, fontSize = 12.sp)
                    }
                    if (selected) {
                        Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = Mint, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}
