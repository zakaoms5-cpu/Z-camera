package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.GridMode
import com.example.data.model.NormalizedRect
import com.example.data.model.QrScanResult
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.HorizonAlignedGreen
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ViewfinderPillBg
import com.example.ui.theme.ZBlue
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun GridOverlay(
    gridMode: GridMode,
    modifier: Modifier = Modifier
) {
    if (gridMode == GridMode.NONE) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val color = Color.White.copy(alpha = 0.28f)
        val stroke = 1.dp.toPx()
        when (gridMode) {
            GridMode.RULE_OF_THIRDS -> {
                for (i in 1..2) {
                    val x = size.width * i / 3f
                    val y = size.height * i / 3f
                    drawLine(color, Offset(x, 0f), Offset(x, size.height), stroke)
                    drawLine(color, Offset(0f, y), Offset(size.width, y), stroke)
                }
            }
            GridMode.GOLDEN_RATIO -> {
                val g1 = 0.382f
                val g2 = 0.618f
                drawLine(color, Offset(size.width * g1, 0f), Offset(size.width * g1, size.height), stroke)
                drawLine(color, Offset(size.width * g2, 0f), Offset(size.width * g2, size.height), stroke)
                drawLine(color, Offset(0f, size.height * g1), Offset(size.width, size.height * g1), stroke)
                drawLine(color, Offset(0f, size.height * g2), Offset(size.width, size.height * g2), stroke)
            }
            GridMode.SQUARE -> {
                val side = min(size.width, size.height)
                val left = (size.width - side) / 2f
                val top = (size.height - side) / 2f
                drawRect(
                    color = Color.White.copy(alpha = 0.55f),
                    topLeft = Offset(left, top),
                    size = Size(side, side),
                    style = Stroke(stroke * 1.4f)
                )
            }
            GridMode.NONE -> Unit
        }
    }
}

@Composable
fun HorizonLevelOverlay(
    rollDegrees: Float,
    modifier: Modifier = Modifier
) {
    val aligned = abs(rollDegrees) < 1.5f
    val color = if (aligned) HorizonAlignedGreen else Color.White.copy(alpha = 0.72f)

    Canvas(modifier = modifier.size(width = 160.dp, height = 40.dp)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val gap = 14.dp.toPx()
        val lineLen = 36.dp.toPx()

        // Fixed reference ticks
        drawLine(Color.White.copy(alpha = 0.45f), Offset(cx - gap - 18.dp.toPx(), cy), Offset(cx - gap, cy), 1.5.dp.toPx())
        drawLine(Color.White.copy(alpha = 0.45f), Offset(cx + gap, cy), Offset(cx + gap + 18.dp.toPx(), cy), 1.5.dp.toPx())

        rotate(degrees = -rollDegrees.coerceIn(-45f, 45f), pivot = Offset(cx, cy)) {
            drawLine(color, Offset(cx - lineLen / 2f, cy), Offset(cx + lineLen / 2f, cy), if (aligned) 2.5.dp.toPx() else 1.8.dp.toPx())
            drawCircle(color, radius = if (aligned) 4.dp.toPx() else 3.dp.toPx(), center = Offset(cx, cy))
        }
    }
}

@Composable
fun FocusReticleOverlay(
    focusPoint: Pair<Float, Float>?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = focusPoint != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        focusPoint?.let { (x, y) ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((x - 36.dp.toPx()).roundToInt(), (y - 36.dp.toPx()).roundToInt()) }
                    .size(72.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRoundRect(
                        color = FocusAmber,
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    val m = 8.dp.toPx()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    drawLine(FocusAmber, Offset(cx, 0f), Offset(cx, m), 2.dp.toPx())
                    drawLine(FocusAmber, Offset(cx, size.height - m), Offset(cx, size.height), 2.dp.toPx())
                    drawLine(FocusAmber, Offset(0f, cy), Offset(m, cy), 2.dp.toPx())
                    drawLine(FocusAmber, Offset(size.width - m, cy), Offset(size.width, cy), 2.dp.toPx())
                }
            }
        }
    }
}

@Composable
fun LiveHistogramView(
    bins: FloatArray,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ViewfinderPillBg,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
        modifier = modifier.size(width = 112.dp, height = 46.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            if (bins.isEmpty()) return@Canvas
            val path = Path().apply {
                moveTo(0f, size.height)
                bins.forEachIndexed { idx, value ->
                    val x = idx.toFloat() / (bins.size - 1).coerceAtLeast(1) * size.width
                    val y = size.height - (value.coerceIn(0f, 1f) * size.height * 0.92f)
                    lineTo(x, y)
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(path = path, color = Color.White.copy(alpha = 0.72f))
            drawLine(
                color = ZBlue.copy(alpha = 0.8f),
                start = Offset(size.width * 0.5f, 0f),
                end = Offset(size.width * 0.5f, size.height),
                strokeWidth = 0.8.dp.toPx()
            )
        }
    }
}

@Composable
fun FocusPeakingOverlay(
    bitmap: Bitmap?,
    modifier: Modifier = Modifier
) {
    bitmap ?: return
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alpha = 0.75f,
        modifier = modifier.fillMaxSize()
    )
}

@Composable
fun DocumentBoundsOverlay(
    bounds: NormalizedRect?,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val rect = bounds ?: NormalizedRect(0.12f, 0.14f, 0.88f, 0.82f)
        val color = if (bounds != null) ZBlue else Color.White.copy(alpha = 0.45f)
        val left = rect.left * size.width
        val top = rect.top * size.height
        val right = rect.right * size.width
        val bottom = rect.bottom * size.height
        drawRect(
            color = color.copy(alpha = if (bounds != null) 0.12f else 0f),
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(left, top),
            size = Size(right - left, bottom - top),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style = Stroke(width = 2.5.dp.toPx())
        )
    }
}

@Composable
fun QrResultCard(
    result: QrScanResult,
    onCopy: () -> Unit,
    onOpenUrl: (() -> Unit)?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color(0xEE0E141F),
        border = BorderStroke(1.dp, ZBlue.copy(alpha = 0.6f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("qr_result_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCodeScanner,
                        contentDescription = null,
                        tint = ZBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(
                            when {
                                result.isUrl -> R.string.qr_type_url
                                result.isWifi -> R.string.qr_type_wifi
                                else -> R.string.qr_type_text
                            }
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = ZBlue
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = result.displayValue,
                color = Color.White,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 13.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onCopy,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.ContentCopy, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.cd_copy), color = Color.White)
                }
                if (onOpenUrl != null && result.isUrl) {
                    Button(
                        onClick = onOpenUrl,
                        colors = ButtonDefaults.buttonColors(containerColor = ZBlue),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Outlined.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.cd_open_link))
                    }
                }
            }
        }
    }
}
