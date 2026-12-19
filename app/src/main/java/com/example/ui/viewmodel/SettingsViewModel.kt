package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AppLanguage
import com.example.data.model.CapabilityReport
import com.example.data.model.GridMode
import com.example.data.model.JpegQualityOption
import com.example.data.model.StorageInfo
import com.example.data.model.ThemeMode
import com.example.data.model.TimerOption
import com.example.data.model.UserSettings
import com.example.data.model.VideoFpsOption
import com.example.data.model.VideoQualityOption
import com.example.data.repository.CapabilityRepository
import com.example.data.repository.MediaRepository
import com.example.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val mediaRepository = MediaRepository(application)
    private val capabilityRepository = CapabilityRepository(application)

    val settings: StateFlow<UserSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val _storageInfo = MutableStateFlow(mediaRepository.getStorageInfo())
    val storageInfo: StateFlow<StorageInfo> = _storageInfo.asStateFlow()

    private val _capabilityReport = MutableStateFlow<CapabilityReport?>(null)
    val capabilityReport: StateFlow<CapabilityReport?> = _capabilityReport.asStateFlow()

    init {
        refreshDiagnostics()
    }

    fun refreshDiagnostics() {
        _storageInfo.value = mediaRepository.getStorageInfo()
        viewModelScope.launch {
            _capabilityReport.value = capabilityRepository.detectCapabilities()
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    fun setLanguage(lang: AppLanguage) = viewModelScope.launch { settingsRepository.setLanguage(lang) }
    fun setJpegQuality(q: JpegQualityOption) = viewModelScope.launch { settingsRepository.setJpegQuality(q) }
    fun setPhotoResolution(res: String) = viewModelScope.launch { settingsRepository.setPhotoResolution(res) }
    fun setTimerOption(t: TimerOption) = viewModelScope.launch { settingsRepository.setTimerOption(t) }
    fun setGridMode(g: GridMode) = viewModelScope.launch { settingsRepository.setGridMode(g) }
    fun setShowHorizon(v: Boolean) = viewModelScope.launch { settingsRepository.setShowHorizon(v) }
    fun setMirrorFront(v: Boolean) = viewModelScope.launch { settingsRepository.setMirrorFront(v) }
    fun setHapticFeedback(v: Boolean) = viewModelScope.launch { settingsRepository.setHapticFeedback(v) }
    fun setGeotagEnabled(v: Boolean) = viewModelScope.launch { settingsRepository.setGeotagEnabled(v) }
    fun setVideoQuality(q: VideoQualityOption) = viewModelScope.launch { settingsRepository.setVideoQuality(q) }
    fun setVideoFps(f: VideoFpsOption) = viewModelScope.launch { settingsRepository.setVideoFps(f) }
    fun setVideoStabilization(v: Boolean) = viewModelScope.launch { settingsRepository.setVideoStabilization(v) }
    fun setRecordAudio(v: Boolean) = viewModelScope.launch { settingsRepository.setRecordAudio(v) }
    fun setTimelapseInterval(sec: Int) = viewModelScope.launch { settingsRepository.setTimelapseInterval(sec) }
    fun setProHistogram(v: Boolean) = viewModelScope.launch { settingsRepository.setProHistogram(v) }
    fun setProPeaking(v: Boolean) = viewModelScope.launch { settingsRepository.setProPeaking(v) }
    fun setProRaw(v: Boolean) = viewModelScope.launch { settingsRepository.setProRaw(v) }
}
