package com.vplay.player.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vplay.player.ui.theme.Amber
import com.vplay.player.ui.theme.InkElevated
import com.vplay.player.ui.theme.Mint
import com.vplay.player.ui.theme.Rose
import com.vplay.player.ui.theme.TextMuted
import com.vplay.player.ui.theme.TextPrimary
import com.vplay.player.ui.theme.TextSecondary
import com.vplay.player.util.formatDuration
import com.vplay.player.util.formatSpeed
import java.util.Locale
import kotlin.math.roundToInt

const val SEEK_STEP_MS = 10_000L

@Composable
fun PlayerSeekBar(
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    modifier: Modifier = Modifier,
    accent: Color = Mint,
    onScrubStart: () -> Unit = {},
    onScrub: (Long) -> Unit = {},
    onScrubEnd: (Long) -> Unit = {},
) {
    var scrubFraction by remember { mutableStateOf<Float?>(null) }
    val duration = durationMs.coerceAtLeast(1L)
    val shownFraction = scrubFraction ?: (positionMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .pointerInput(durationMs) {
                if (durationMs <= 0L) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    onScrubStart()
                    fun msAt(x: Float): Long =
                        ((x / size.width.toFloat()).coerceIn(0f, 1f) * durationMs).toLong()
                    var lastMs = msAt(down.position.x)
                    scrubFraction = down.position.x / size.width.toFloat()
                    onScrub(lastMs)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        lastMs = msAt(change.position.x)
                        scrubFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrub(lastMs)
                        change.consume()
                        if (!change.pressed) break
                    }
                    scrubFraction = null
                    onScrubEnd(lastMs)
                }
            },
    ) {
        val centerY = size.height / 2f
        val thumbR = if (scrubFraction != null) 8.dp.toPx() else 6.dp.toPx()
        val startX = thumbR + 2.dp.toPx()
        val endX = size.width - thumbR - 2.dp.toPx()
        val usable = (endX - startX).coerceAtLeast(1f)
        fun xFor(fraction: Float) = startX + usable * fraction.coerceIn(0f, 1f)
        val trackH = if (scrubFraction != null) 5.dp.toPx() else 4.dp.toPx()

        drawLine(
            color = Color.White.copy(alpha = 0.22f),
            start = Offset(startX, centerY),
            end = Offset(endX, centerY),
            strokeWidth = trackH,
            cap = StrokeCap.Round,
        )
        val bufferedFraction = (bufferedMs.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
        if (bufferedFraction > 0f) {
            drawLine(
                color = Color.White.copy(alpha = 0.42f),
                start = Offset(startX, centerY),
                end = Offset(xFor(bufferedFraction), centerY),
                strokeWidth = trackH,
                cap = StrokeCap.Round,
            )
        }
        if (shownFraction > 0f) {
            drawLine(
                color = accent,
                start = Offset(startX, centerY),
                end = Offset(xFor(shownFraction), centerY),
                strokeWidth = trackH,
                cap = StrokeCap.Round,
            )
        }
        val thumbCenter = Offset(xFor(shownFraction), centerY)
        drawCircle(color = Color.White, radius = thumbR, center = thumbCenter)
        drawCircle(color = accent, radius = thumbR * 0.45f, center = thumbCenter)
    }
}

@Composable
fun PlayerTopBar(
    title: String,
    subtitle: String,
    hdrLabel: String? = null,
    onBack: () -> Unit,
    onRotate: () -> Unit,
    canPip: Boolean,
    onEnterPip: () -> Unit,
    onOpenSubtitle: () -> Unit,
    softwareDecoder: Boolean,
    onToggleDecoder: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.35f), Color.Transparent),
                ),
            )
            .statusBarsPadding()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hdrLabel != null) {
                    Spacer(Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(5.dp),
                        color = Amber.copy(alpha = 0.2f),
                        contentColor = Amber,
                    ) {
                        Text(
                            text = hdrLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onRotate) {
            Icon(Icons.Rounded.ScreenRotation, contentDescription = "Rotate screen", tint = TextPrimary)
        }
        if (canPip) {
            IconButton(onClick = onEnterPip) {
                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "Picture in picture", tint = TextPrimary)
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = TextPrimary)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = InkElevated,
            ) {
                DropdownMenuItem(
                    text = { Text("Open subtitle file", color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null, tint = TextSecondary) },
                    onClick = {
                        menuOpen = false
                        onOpenSubtitle()
                    },
                )
                DropdownMenuItem(
                    text = { Text("Software decoder", color = TextPrimary) },
                    leadingIcon = {
                        if (softwareDecoder) Icon(Icons.Rounded.Check, contentDescription = null, tint = Mint)
                    },
                    onClick = {
                        menuOpen = false
                        onToggleDecoder()
                    },
                )
            }
        }
    }
}

@Composable
fun PlayerBottomBar(
    isPlaying: Boolean,
    ended: Boolean,
    positionMs: Long,
    bufferedMs: Long,
    durationMs: Long,
    scrubTargetMs: Long?,
    speed: Float,
    resizeMode: ResizeMode,
    zoomScale: Float,
    hasPrev: Boolean,
    hasNext: Boolean,
    onPlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onScrubStart: () -> Unit,
    onScrub: (Long) -> Unit,
    onScrubEnd: (Long) -> Unit,
    onSpeedClick: () -> Unit,
    onTracksClick: () -> Unit,
    onResizeClick: () -> Unit,
    onResetZoom: () -> Unit,
    onLock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.9f)),
                ),
            )
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .padding(top = 30.dp, bottom = 8.dp),
    ) {
        val shownPosition = scrubTargetMs ?: positionMs
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            Text(
                text = formatDuration(shownPosition),
                color = if (scrubTargetMs != null) Mint else TextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = formatDuration(durationMs),
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        PlayerSeekBar(
            positionMs = positionMs,
            bufferedMs = bufferedMs,
            durationMs = durationMs,
            onScrubStart = onScrubStart,
            onScrub = onScrub,
            onScrubEnd = onScrubEnd,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrev, enabled = hasPrev) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous video",
                    tint = if (hasPrev) TextPrimary else TextMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(30.dp),
                )
            }
            IconButton(onClick = { onSeekBy(-SEEK_STEP_MS) }) {
                Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10 seconds", tint = TextPrimary, modifier = Modifier.size(28.dp))
            }
            Surface(
                onClick = onPlayPause,
                shape = CircleShape,
                color = Mint,
                contentColor = Color(0xFF042F2E),
                modifier = Modifier.size(54.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            ended -> Icons.Rounded.Replay
                            isPlaying -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
            IconButton(onClick = { onSeekBy(SEEK_STEP_MS) }) {
                Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = TextPrimary, modifier = Modifier.size(28.dp))
            }
            IconButton(onClick = onNext, enabled = hasNext) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next video",
                    tint = if (hasNext) TextPrimary else TextMuted.copy(alpha = 0.4f),
                    modifier = Modifier.size(30.dp),
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OptionPill(
                    icon = Icons.Rounded.Speed,
                    label = formatSpeed(speed),
                    active = kotlin.math.abs(speed - 1f) > 0.001f,
                    onClick = onSpeedClick,
                )
                OptionPill(
                    icon = Icons.Rounded.Subtitles,
                    label = "Tracks",
                    onClick = onTracksClick,
                )
                OptionPill(
                    icon = Icons.Rounded.AspectRatio,
                    label = resizeMode.shortLabel,
                    active = resizeMode != ResizeMode.FIT,
                    onClick = onResizeClick,
                )
                if (zoomScale > 1.01f) {
                    OptionPill(
                        icon = Icons.Rounded.ZoomIn,
                        label = String.format(Locale.US, "%.1f× · Reset", zoomScale),
                        active = true,
                        onClick = onResetZoom,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            OptionPill(
                icon = Icons.Rounded.Lock,
                label = "Lock",
                onClick = onLock,
            )
        }
    }
}

@Composable
fun OptionPill(
    icon: ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (active) Mint.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.1f),
        contentColor = if (active) Mint else TextPrimary,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        }
    }
}

@Composable
fun GestureHudOverlay(hud: PlayerHud?, modifier: Modifier = Modifier) {
    var lastHud by remember { mutableStateOf(hud) }
    LaunchedEffect(hud) {
        if (hud != null) lastHud = hud
    }
    AnimatedVisibility(
        visible = hud != null,
        enter = fadeIn(tween(110)),
        exit = fadeOut(tween(260)),
        modifier = modifier,
    ) {
        val shown = lastHud ?: return@AnimatedVisibility
        Surface(
            color = Color.Black.copy(alpha = 0.78f),
            shape = RoundedCornerShape(18.dp),
            contentColor = TextPrimary,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(shown.kind.icon, contentDescription = null, tint = Mint, modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(6.dp))
                Text(
                    text = shown.title,
                    color = TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!shown.subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = shown.subtitle,
                        color = TextSecondary,
                        fontSize = 12.sp,
                    )
                }
                val progress = shown.progress
                if (progress != null) {
                    Spacer(Modifier.height(9.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.width(150.dp).height(5.dp),
                        color = Mint,
                        trackColor = Color.White.copy(alpha = 0.2f),
                        gapSize = 0.dp,
                    )
                }
            }
        }
    }
}

@Composable
fun CenterPlayButton(
    visible: Boolean,
    ended: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(120)), exit = fadeOut(tween(160))) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.48f),
            contentColor = TextPrimary,
            modifier = Modifier.size(76.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when {
                        ended -> Icons.Rounded.Replay
                        isPlaying -> Icons.Rounded.Pause
                        else -> Icons.Rounded.PlayArrow
                    },
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(44.dp),
                )
            }
        }
    }
}

@Composable
fun BufferingOverlay(visible: Boolean) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(150)), exit = fadeOut(tween(250))) {
        Surface(
            color = Color.Black.copy(alpha = 0.45f),
            shape = CircleShape,
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = Mint,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(36.dp),
                )
            }
        }
    }
}

@Composable
fun SpeedBoostPill(visible: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(100)), exit = fadeOut(tween(150)), modifier = modifier) {
        Surface(
            color = Color.Black.copy(alpha = 0.66f),
            shape = RoundedCornerShape(50),
            contentColor = Mint,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.FastForward, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("2× speed", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun UnlockButton(visible: Boolean, onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(120)), exit = fadeOut(tween(150)), modifier = modifier) {
        Surface(
            onClick = onUnlock,
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.58f),
            contentColor = TextPrimary,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.LockOpen, contentDescription = "Unlock controls", modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Tap to unlock", fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun ErrorOverlay(
    message: String,
    softwareDecoder: Boolean,
    onRetry: () -> Unit,
    onTrySoftware: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.88f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = Rose,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Can't play this video",
            color = TextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message.ifBlank { "The file may use a codec this device doesn't support." },
            color = TextSecondary,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            textAlign = TextAlign.Center,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF042F2E)),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 26.dp, vertical = 12.dp),
        ) {
            Text("Try again", fontWeight = FontWeight.SemiBold)
        }
        if (!softwareDecoder) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onTrySoftware,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
            ) {
                Text("Try software decoder", color = Mint, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(4.dp))
        TextButton(onClick = onBack) {
            Text("Go back", color = TextSecondary)
        }
    }
}

@Composable
fun PlayerScrimOverlay(color: Color, modifier: Modifier = Modifier) {
    Box(modifier = modifier.background(color))
}

internal fun formatSpeedOrPercent(value: Float): String = "${(value * 100).roundToInt()}%"
