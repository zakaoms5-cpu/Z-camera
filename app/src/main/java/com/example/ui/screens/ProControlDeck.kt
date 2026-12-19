package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CameraDeviceCapability
import com.example.data.model.LiveTelemetry
import com.example.data.model.ManualProState
import com.example.data.model.ProParameter
import com.example.data.model.STANDARD_SHUTTER_PRESETS
import com.example.data.model.UserSettings
import com.example.data.model.WhiteBalanceMode
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ViewfinderPillBg
import com.example.ui.theme.ZBlue

@Composable
fun ProTelemetryBar(
    telemetry: LiveTelemetry,
    settings: UserSettings,
    capability: CameraDeviceCapability?,
    onToggleHistogram: () -> Unit,
    onTogglePeaking: () -> Unit,
    onToggleRaw: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ViewfinderPillBg,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TelemetryChip(label = "ISO", value = telemetry.iso?.toString() ?: "--")
                TelemetryChip(label = "SS", value = telemetry.formatShutter())
                telemetry.aperture?.let {
                    TelemetryChip(label = "F", value = String.format("%.1f", it))
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProTogglePill(
                    label = stringResource(R.string.pro_histogram),
                    active = settings.proShowHistogram,
                    enabled = true,
                    onClick = onToggleHistogram
                )
                ProTogglePill(
                    label = stringResource(R.string.pro_peaking),
                    active = settings.proShowFocusPeaking,
                    enabled = true,
                    onClick = onTogglePeaking
                )
                ProTogglePill(
                    label = stringResource(R.string.pro_raw),
                    active = settings.proCaptureRaw && (capability?.supportsRawDng == true),
                    enabled = capability?.supportsRawDng == true,
                    onClick = onToggleRaw
                )
            }
        }
    }
}

@Composable
private fun TelemetryChip(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            color = FocusAmber.copy(alpha = 0.8f),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 8.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            color = Color.White,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun ProTogglePill(
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(28.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(
                when {
                    !enabled -> Color.White.copy(alpha = 0.05f)
                    active -> ZBlue.copy(alpha = 0.35f)
                    else -> Color.White.copy(alpha = 0.1f)
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> Color.White.copy(alpha = 0.3f)
                active -> ZBlue
                else -> Color.White.copy(alpha = 0.85f)
            },
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ProControlDeck(
    proState: ManualProState,
    selectedParam: ProParameter,
    capability: CameraDeviceCapability?,
    onSelectParam: (ProParameter) -> Unit,
    onIsoChange: (Int?) -> Unit,
    onShutterChange: (Long?) -> Unit,
    onFocusChange: (Float?) -> Unit,
    onWhiteBalanceChange: (WhiteBalanceMode) -> Unit,
    onEvChange: (Int) -> Unit,
    onResetAuto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val supportsManual = capability?.supportsManualSensor == true
    val supportsFocus = capability?.supportsManualFocus == true

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Adjustment tray when a parameter is expanded
        AnimatedVisibility(visible = selectedParam != ProParameter.NONE) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xE60B0F17),
                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    when (selectedParam) {
                        ProParameter.ISO -> {
                            if (!supportsManual) {
                                UnsupportedNotice(stringResource(R.string.pro_manual_unavailable))
                            } else {
                                val minIso = capability.isoMin ?: 100
                                val maxIso = (capability.isoMax ?: 3200).coerceAtMost(6400)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("ISO ($minIso–$maxIso)", color = FocusAmber, style = MaterialTheme.typography.labelMedium)
                                    ProAutoChip(isAuto = !proState.isIsoManual) { onIsoChange(null) }
                                }
                                Slider(
                                    value = proState.isoValue.toFloat().coerceIn(minIso.toFloat(), maxIso.toFloat()),
                                    onValueChange = { onIsoChange(it.toInt()) },
                                    valueRange = minIso.toFloat()..maxIso.toFloat(),
                                    colors = SliderDefaults.colors(thumbColor = FocusAmber, activeTrackColor = FocusAmber)
                                )
                            }
                        }
                        ProParameter.SHUTTER -> {
                            if (!supportsManual) {
                                UnsupportedNotice(stringResource(R.string.pro_manual_unavailable))
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(stringResource(R.string.pro_shutter), color = FocusAmber, style = MaterialTheme.typography.labelMedium)
                                    ProAutoChip(isAuto = !proState.isShutterManual) { onShutterChange(null) }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    STANDARD_SHUTTER_PRESETS.forEach { preset ->
                                        val selected = proState.isShutterManual && proState.shutterTimeNs == preset.nanos
                                        Surface(
                                            onClick = { onShutterChange(preset.nanos) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) FocusAmber else Color.White.copy(alpha = 0.08f)
                                        ) {
                                            Text(
                                                text = preset.label,
                                                color = if (selected) Color(0xFF0A0F18) else Color.White,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        ProParameter.EV -> {
                            val minEv = capability?.aeCompensationMin ?: -4
                            val maxEv = capability?.aeCompensationMax ?: 4
                            val step = capability?.aeCompensationStep ?: 0.33f
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "EV ${String.format("%+.1f", proState.evIndex * step)}",
                                    color = ZBlue,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                ProAutoChip(isAuto = proState.evIndex == 0) { onEvChange(0) }
                            }
                            Slider(
                                value = proState.evIndex.toFloat(),
                                onValueChange = { onEvChange(it.toInt()) },
                                valueRange = minEv.toFloat()..maxEv.toFloat(),
                                steps = (maxEv - minEv - 1).coerceAtLeast(0),
                                colors = SliderDefaults.colors(thumbColor = ZBlue, activeTrackColor = ZBlue)
                            )
                        }
                        ProParameter.FOCUS -> {
                            if (!supportsFocus) {
                                UnsupportedNotice(stringResource(R.string.pro_focus_unavailable))
                            } else {
                                val maxD = capability.minFocusDistance.coerceAtLeast(1f)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${stringResource(R.string.pro_focus_far)}  —  ${stringResource(R.string.pro_focus_near)}",
                                        color = FocusAmber,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                    ProAutoChip(isAuto = !proState.isFocusManual) { onFocusChange(null) }
                                }
                                Slider(
                                    value = proState.focusDistance.coerceIn(0f, maxD),
                                    onValueChange = { onFocusChange(it) },
                                    valueRange = 0f..maxD,
                                    colors = SliderDefaults.colors(thumbColor = FocusAmber, activeTrackColor = FocusAmber)
                                )
                            }
                        }
                        ProParameter.WB -> {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                WhiteBalanceMode.entries.forEach { wb ->
                                    val selected = proState.whiteBalance == wb
                                    Surface(
                                        onClick = { onWhiteBalanceChange(wb) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) ZBlue else Color.White.copy(alpha = 0.08f)
                                    ) {
                                        Text(
                                            text = stringResource(wb.labelRes),
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                        }
                        ProParameter.NONE -> Unit
                    }
                }
            }
        }

        // Main Pro parameter selector bar
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Color(0xCC0A0E16),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ProParamButton(
                    label = stringResource(R.string.pro_iso),
                    value = if (proState.isIsoManual) "${proState.isoValue}" else stringResource(R.string.pro_auto),
                    selected = selectedParam == ProParameter.ISO,
                    active = proState.isIsoManual,
                    supported = supportsManual,
                    onClick = { onSelectParam(ProParameter.ISO) },
                    modifier = Modifier.weight(1f).testTag("pro_iso_button")
                )
                ProParamButton(
                    label = stringResource(R.string.pro_shutter),
                    value = if (proState.isShutterManual) {
                        STANDARD_SHUTTER_PRESETS.minByOrNull { kotlin.math.abs(it.nanos - proState.shutterTimeNs) }?.label ?: "MAN"
                    } else stringResource(R.string.pro_auto),
                    selected = selectedParam == ProParameter.SHUTTER,
                    active = proState.isShutterManual,
                    supported = supportsManual,
                    onClick = { onSelectParam(ProParameter.SHUTTER) },
                    modifier = Modifier.weight(1f).testTag("pro_shutter_button")
                )
                ProParamButton(
                    label = stringResource(R.string.pro_ev),
                    value = String.format("%+.1f", proState.evIndex * (capability?.aeCompensationStep ?: 0.33f)),
                    selected = selectedParam == ProParameter.EV,
                    active = proState.evIndex != 0,
                    supported = true,
                    onClick = { onSelectParam(ProParameter.EV) },
                    modifier = Modifier.weight(1f).testTag("pro_ev_button")
                )
                ProParamButton(
                    label = stringResource(R.string.pro_focus),
                    value = if (proState.isFocusManual) String.format("%.1f", proState.focusDistance) else "AF",
                    selected = selectedParam == ProParameter.FOCUS,
                    active = proState.isFocusManual,
                    supported = supportsFocus,
                    onClick = { onSelectParam(ProParameter.FOCUS) },
                    modifier = Modifier.weight(1f).testTag("pro_focus_button")
                )
                ProParamButton(
                    label = stringResource(R.string.pro_wb),
                    value = stringResource(proState.whiteBalance.labelRes),
                    selected = selectedParam == ProParameter.WB,
                    active = proState.whiteBalance != WhiteBalanceMode.AUTO,
                    supported = true,
                    onClick = { onSelectParam(ProParameter.WB) },
                    modifier = Modifier.weight(1f).testTag("pro_wb_button")
                )
                IconButton(onClick = onResetAuto) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.cd_reset),
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProParamButton(
    label: String,
    value: String,
    selected: Boolean,
    active: Boolean,
    supported: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) ZBlue.copy(alpha = 0.25f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
    ) {
        Text(
            text = label,
            color = when {
                !supported -> Color.White.copy(alpha = 0.35f)
                selected -> ZBlue
                else -> Color.White.copy(alpha = 0.65f)
            },
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 9.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
        Text(
            text = if (supported) value else "N/A",
            color = when {
                !supported -> Color.White.copy(alpha = 0.35f)
                active -> FocusAmber
                else -> Color.White
            },
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun ProAutoChip(isAuto: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (isAuto) ZBlue else Color.White.copy(alpha = 0.12f)
    ) {
        Text(
            text = stringResource(R.string.pro_auto),
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun UnsupportedNotice(text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(vertical = 6.dp)
    ) {
        Icon(Icons.Outlined.Info, null, tint = FocusAmber, modifier = Modifier.size(18.dp))
        Text(text = text, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall)
    }
}
