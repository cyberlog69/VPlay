package com.vplay.player.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vplay.player.data.CodecCatalog
import com.vplay.player.data.CodecSupportReport
import com.vplay.player.data.CodecSupportRow
import com.vplay.player.data.DecoderKind
import com.vplay.player.ui.theme.Amber
import com.vplay.player.ui.theme.InkCard
import com.vplay.player.ui.theme.InkElevated
import com.vplay.player.ui.theme.InkOutline
import com.vplay.player.ui.theme.Mint
import com.vplay.player.ui.theme.Rose
import com.vplay.player.ui.theme.Sky
import com.vplay.player.ui.theme.TextMuted
import com.vplay.player.ui.theme.TextPrimary
import com.vplay.player.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodecSupportSheet(
    report: CodecSupportReport?,
    onDismiss: () -> Unit,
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
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = "Codec support",
                color = TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "What this phone can decode. Hardware and software decoders come from " +
                    "Android's MediaCodec; FFmpeg is bundled with VPlay for software audio decoding.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
            )
            Spacer(Modifier.height(12.dp))

            if (report == null) {
                Row(
                    modifier = Modifier.padding(vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(
                        color = Mint,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text("Checking device decoders…", color = TextSecondary, fontSize = 13.sp)
                }
            } else {
                val videoCount = report.video.count { it.supported }
                val audioCount = report.audio.count { it.supported }
                Text(
                    text = "$videoCount of ${report.video.size} video codecs and " +
                        "$audioCount of ${report.audio.size} audio formats available",
                    color = Mint,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )

                CodecSection(title = "Video", rows = report.video)
                CodecSection(title = "Audio", rows = report.audio)

                SectionHeader("Containers")
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CodecCatalog.containers.forEach { container ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = InkCard,
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(
                                    text = container.name,
                                    color = TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = container.extensions,
                                    color = TextSecondary,
                                    fontSize = 10.sp,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                Text(
                    text = "Badges: Hardware / Software = platform MediaCodec decoders on this " +
                        "device; FFmpeg = decoder bundled inside VPlay.\n\n" +
                        "VP6, ProRes, RealVideo and MPEG-1 video are not supported. 10-bit, 4K, " +
                        "HDR and Dolby Vision playback also depend on this device's decoder and display.",
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        color = TextMuted,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp, start = 2.dp),
    )
}

@Composable
private fun CodecSection(title: String, rows: List<CodecSupportRow>) {
    SectionHeader(title)
    rows.forEachIndexed { index, row ->
        CodecRow(row)
        if (index != rows.lastIndex) {
            HorizontalDivider(color = InkOutline.copy(alpha = 0.55f))
        }
    }
}

@Composable
private fun CodecRow(row: CodecSupportRow) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
    ) {
        Text(
            text = row.name,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = row.detail,
            color = TextSecondary,
            fontSize = 11.sp,
            lineHeight = 15.sp,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (row.kinds.isEmpty()) {
                KindBadge("Not supported", Rose)
            } else {
                row.kinds.forEach { kind ->
                    when (kind) {
                        DecoderKind.HARDWARE -> KindBadge("Hardware", Mint)
                        DecoderKind.SOFTWARE -> KindBadge("Software", Sky)
                        DecoderKind.FFMPEG -> KindBadge("FFmpeg", Amber)
                    }
                }
            }
        }
    }
}

@Composable
private fun KindBadge(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.16f),
        contentColor = color,
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}
