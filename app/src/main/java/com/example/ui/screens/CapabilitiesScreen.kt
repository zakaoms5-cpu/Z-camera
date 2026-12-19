package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.FeatureStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZColors
import com.example.ui.theme.ZBlue
import com.example.ui.viewmodel.SettingsViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapabilitiesScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val report by viewModel.capabilityReport.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val copiedMsg = stringResource(R.string.caps_copied)
    val extras = LocalZColors.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.caps_title), style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    report?.let { r ->
                        IconButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Z Camera Diagnostics", r.toShareableText()))
                            scope.launch { snackbarHostState.showSnackbar(copiedMsg) }
                        }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.action_copy_report))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        val r = report
        if (r == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ZBlue)
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(stringResource(R.string.caps_device_header), style = MaterialTheme.typography.labelMedium, color = ZBlue)
                Spacer(Modifier.height(6.dp))
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        CapRow("Device", "${r.deviceManufacturer} ${r.deviceModel}")
                        CapRow("Android", "${r.androidVersion} (API ${r.sdkInt})")
                        CapRow(
                            stringResource(R.string.caps_concurrent),
                            stringResource(if (r.hasConcurrentCameras) R.string.caps_yes else R.string.caps_no)
                        )
                    }
                }
            }

            item {
                Text(
                    stringResource(R.string.caps_camera_header, r.cameras.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = ZBlue
                )
            }

            items(r.cameras) { cam ->
                Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "Camera ${cam.cameraId} — ${cam.lensFacingLabel}",
                            style = MaterialTheme.typography.titleSmall,
                            color = ZBlue
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        CapRow(stringResource(R.string.caps_hw_level), cam.hardwareLevel)
                        CapRow(stringResource(R.string.caps_manual_sensor), stringResource(if (cam.supportsManualSensor) R.string.caps_yes else R.string.caps_no))
                        CapRow(stringResource(R.string.caps_raw_dng), stringResource(if (cam.supportsRawDng) R.string.caps_yes else R.string.caps_no))
                        CapRow(stringResource(R.string.caps_zoom), "${String.format("%.1f", cam.minZoom)}× – ${String.format("%.1f", cam.maxZoom)}×")
                        if (cam.isoMin != null && cam.isoMax != null) {
                            CapRow(stringResource(R.string.caps_iso_range), "${cam.isoMin} – ${cam.isoMax}")
                        }
                        CapRow(stringResource(R.string.caps_min_focus), String.format("%.2f D", cam.minFocusDistance))
                        cam.maxPhotoSize?.let {
                            CapRow(stringResource(R.string.caps_max_photo), "${it.width} × ${it.height}")
                        }
                        cam.maxVideoSize?.let {
                            CapRow(stringResource(R.string.caps_max_video), "${it.width} × ${it.height}")
                        }
                        CapRow(
                            stringResource(R.string.caps_high_speed),
                            cam.highSpeedFpsRanges.ifEmpty { listOf(stringResource(R.string.caps_none)) }.joinToString()
                        )
                        CapRow(
                            stringResource(R.string.caps_extensions),
                            cam.extensionsSupported.ifEmpty { listOf(stringResource(R.string.caps_none)) }.joinToString()
                        )
                    }
                }
            }

            item {
                Text(stringResource(R.string.caps_matrix_header), style = MaterialTheme.typography.labelMedium, color = ZBlue)
            }

            items(r.featureMatrix) { item ->
                val badgeColor = when (item.status) {
                    FeatureStatus.VERIFIED, FeatureStatus.IMPLEMENTED -> extras.verifiedGreen
                    FeatureStatus.FALLBACK -> extras.warningAmber
                    FeatureStatus.UNSUPPORTED -> extras.unsupportedRed
                }
                val badgeText = when (item.status) {
                    FeatureStatus.IMPLEMENTED -> stringResource(R.string.caps_status_implemented)
                    FeatureStatus.VERIFIED -> stringResource(R.string.caps_status_verified)
                    FeatureStatus.FALLBACK -> stringResource(R.string.caps_status_fallback)
                    FeatureStatus.UNSUPPORTED -> stringResource(R.string.caps_status_unsupported)
                }
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).padding(end = 8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(badgeColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = badgeText,
                                    color = badgeColor,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

@Composable
private fun CapRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
