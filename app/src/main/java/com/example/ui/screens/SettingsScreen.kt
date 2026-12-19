package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.DeveloperBoard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.GridMode
import com.example.data.model.JpegQualityOption
import com.example.data.model.ThemeMode
import com.example.data.model.TimerOption
import com.example.data.model.VideoFpsOption
import com.example.data.model.VideoQualityOption
import com.example.ui.theme.ZBlue
import com.example.ui.viewmodel.SettingsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onOpenCapabilities: () -> Unit
) {
    BackHandler { onBack() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val storage by viewModel.storageInfo.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showAbout by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshDiagnostics()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineSmall) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // APPEARANCE
            item { SectionHeader(stringResource(R.string.settings_cat_appearance)) }
            item {
                SettingsCard {
                    Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    val themes = listOf(
                        ThemeMode.SYSTEM to R.string.theme_system,
                        ThemeMode.LIGHT to R.string.theme_light,
                        ThemeMode.DARK to R.string.theme_dark
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        themes.forEachIndexed { idx, (mode, labelRes) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = themes.size),
                                onClick = { viewModel.setThemeMode(mode) },
                                selected = settings.themeMode == mode,
                                modifier = Modifier.testTag("theme_${mode.name.lowercase()}")
                            ) {
                                Text(stringResource(labelRes), maxLines = 1)
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    val langs = listOf(
                        AppLanguage.ENGLISH to R.string.lang_english,
                        AppLanguage.ARABIC to R.string.lang_arabic
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        langs.forEachIndexed { idx, (lang, labelRes) ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(index = idx, count = langs.size),
                                onClick = { viewModel.setLanguage(lang) },
                                selected = settings.language == lang,
                                modifier = Modifier.testTag("lang_${lang.code}")
                            ) {
                                Text(stringResource(labelRes), maxLines = 1)
                            }
                        }
                    }
                }
            }

            // PHOTO
            item { SectionHeader(stringResource(R.string.settings_cat_photo)) }
            item {
                SettingsCard {
                    CycleRow(
                        title = stringResource(R.string.settings_photo_quality),
                        value = stringResource(settings.jpegQuality.labelRes)
                    ) {
                        val all = JpegQualityOption.entries
                        viewModel.setJpegQuality(all[(all.indexOf(settings.jpegQuality) + 1) % all.size])
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    CycleRow(
                        title = stringResource(R.string.settings_timer),
                        value = stringResource(settings.timerOption.labelRes)
                    ) {
                        val all = TimerOption.entries
                        viewModel.setTimerOption(all[(all.indexOf(settings.timerOption) + 1) % all.size])
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    CycleRow(
                        title = stringResource(R.string.settings_grid),
                        value = stringResource(settings.gridMode.labelRes)
                    ) {
                        val all = GridMode.entries
                        viewModel.setGridMode(all[(all.indexOf(settings.gridMode) + 1) % all.size])
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(stringResource(R.string.settings_horizon), checked = settings.showHorizonLevel) {
                        viewModel.setShowHorizon(it)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(stringResource(R.string.settings_mirror_front), checked = settings.mirrorFrontCamera) {
                        viewModel.setMirrorFront(it)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(stringResource(R.string.settings_capture_feedback), checked = settings.hapticFeedback) {
                        viewModel.setHapticFeedback(it)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(
                        title = stringResource(R.string.settings_geotag),
                        subtitle = stringResource(R.string.settings_geotag_sub),
                        checked = settings.geotagEnabled
                    ) { viewModel.setGeotagEnabled(it) }
                }
            }

            // VIDEO
            item { SectionHeader(stringResource(R.string.settings_cat_video)) }
            item {
                SettingsCard {
                    CycleRow(
                        title = stringResource(R.string.settings_video_quality),
                        value = settings.videoQuality.label
                    ) {
                        val all = VideoQualityOption.entries
                        viewModel.setVideoQuality(all[(all.indexOf(settings.videoQuality) + 1) % all.size])
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    CycleRow(
                        title = stringResource(R.string.settings_video_fps),
                        value = settings.videoFps.label
                    ) {
                        val all = VideoFpsOption.entries
                        viewModel.setVideoFps(all[(all.indexOf(settings.videoFps) + 1) % all.size])
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(stringResource(R.string.settings_video_stab), checked = settings.videoStabilization) {
                        viewModel.setVideoStabilization(it)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(stringResource(R.string.settings_video_audio), checked = settings.recordAudio) {
                        viewModel.setRecordAudio(it)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    CycleRow(
                        title = stringResource(R.string.settings_timelapse_interval),
                        value = "${settings.timelapseIntervalSeconds}s"
                    ) {
                        val choices = listOf(1, 2, 5, 10)
                        val next = choices[(choices.indexOf(settings.timelapseIntervalSeconds) + 1) % choices.size]
                        viewModel.setTimelapseInterval(next)
                    }
                }
            }

            // PRO
            item { SectionHeader(stringResource(R.string.settings_cat_pro)) }
            item {
                SettingsCard {
                    ToggleRow(stringResource(R.string.settings_pro_histogram), checked = settings.proShowHistogram) {
                        viewModel.setProHistogram(it)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(stringResource(R.string.settings_pro_peaking), checked = settings.proShowFocusPeaking) {
                        viewModel.setProPeaking(it)
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ToggleRow(stringResource(R.string.settings_pro_raw), checked = settings.proCaptureRaw) {
                        viewModel.setProRaw(it)
                    }
                }
            }

            // GENERAL
            item { SectionHeader(stringResource(R.string.settings_cat_general)) }
            item {
                SettingsCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Folder, null, tint = ZBlue)
                        Column {
                            Text(stringResource(R.string.settings_save_location), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.settings_save_location_value),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.Storage, null, tint = ZBlue)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.settings_storage), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(
                                    R.string.settings_storage_detail,
                                    Formatter.formatFileSize(context, storage.freeBytes),
                                    Formatter.formatFileSize(context, storage.totalBytes)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { storage.usedFraction },
                                color = ZBlue,
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    NavRow(
                        icon = Icons.Outlined.Security,
                        title = stringResource(R.string.settings_permissions),
                        subtitle = stringResource(R.string.settings_permissions_sub)
                    ) {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    NavRow(
                        icon = Icons.Outlined.DeveloperBoard,
                        title = stringResource(R.string.settings_capabilities),
                        subtitle = stringResource(R.string.settings_capabilities_sub),
                        testTag = "open_capabilities_button",
                        onClick = onOpenCapabilities
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                    NavRow(
                        icon = Icons.Outlined.Info,
                        title = stringResource(R.string.settings_about),
                        subtitle = "Z Camera v1.0.0",
                        onClick = { showAbout = true }
                    )
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text(stringResource(R.string.settings_about)) },
            text = { Text(stringResource(R.string.settings_about_body)) },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(R.string.action_ok))
                }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = ZBlue,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 6.dp, top = 8.dp)
    )
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.onPrimary, checkedTrackColor = ZBlue)
        )
    }
}

@Composable
private fun CycleRow(
    title: String,
    value: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.labelLarge, color = ZBlue)
    }
}

@Composable
private fun NavRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = ZBlue, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
