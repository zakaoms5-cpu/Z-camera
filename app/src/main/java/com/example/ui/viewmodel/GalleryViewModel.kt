package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.ExifDetails
import com.example.data.model.MediaAlbum
import com.example.data.model.MediaItem
import com.example.data.repository.MediaRepository
import com.example.data.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class GalleryTab {
    ALL, PHOTOS, VIDEOS, ALBUMS, FAVORITES
}

data class GalleryUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val selectedTab: GalleryTab = GalleryTab.ALL,
    val selectedAlbumFilter: String? = null,
    val items: List<MediaItem> = emptyList(),
    val albums: List<MediaAlbum> = emptyList(),
    val activeViewerItem: MediaItem? = null,
    val activeExif: ExifDetails? = null
)

class GalleryViewModel(application: Application) : AndroidViewModel(application) {

    private val mediaRepository = MediaRepository(application)
    private val settingsRepository = SettingsRepository(application)

    private val _uiState = MutableStateFlow(GalleryUiState())
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            runCatching {
                val favs = settingsRepository.settingsFlow.first().favoriteUris
                val items = mediaRepository.loadZCameraMedia(favs)
                val albums = mediaRepository.buildAlbums(items)
                val currentViewer = _uiState.value.activeViewerItem?.let { v ->
                    items.firstOrNull { it.uri == v.uri }
                }
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    items = items,
                    albums = albums,
                    activeViewerItem = currentViewer
                )
            }.onFailure { e ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = e.localizedMessage ?: "Failed to load media"
                )
            }
        }
    }

    fun selectTab(tab: GalleryTab) {
        _uiState.value = _uiState.value.copy(selectedTab = tab, selectedAlbumFilter = null)
    }

    fun selectAlbum(albumName: String?) {
        _uiState.value = _uiState.value.copy(selectedAlbumFilter = albumName)
    }

    fun openViewer(item: MediaItem) {
        _uiState.value = _uiState.value.copy(activeViewerItem = item, activeExif = null)
        viewModelScope.launch {
            val exif = mediaRepository.readExif(item)
            _uiState.value = _uiState.value.copy(activeExif = exif)
        }
    }

    fun closeViewer() {
        _uiState.value = _uiState.value.copy(activeViewerItem = null, activeExif = null)
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            settingsRepository.toggleFavorite(item.uri.toString())
            val newFav = !item.isFavorite
            val updatedList = _uiState.value.items.map {
                if (it.uri == item.uri) it.copy(isFavorite = newFav) else it
            }
            _uiState.value = _uiState.value.copy(
                items = updatedList,
                activeViewerItem = _uiState.value.activeViewerItem?.let {
                    if (it.uri == item.uri) it.copy(isFavorite = newFav) else it
                }
            )
        }
    }

    fun share(item: MediaItem) {
        mediaRepository.shareMedia(item)
    }

    fun delete(item: MediaItem, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = mediaRepository.deleteMedia(item)
            if (ok) {
                val updated = _uiState.value.items.filterNot { it.uri == item.uri }
                _uiState.value = _uiState.value.copy(
                    items = updated,
                    albums = mediaRepository.buildAlbums(updated),
                    activeViewerItem = if (_uiState.value.activeViewerItem?.uri == item.uri) null
                    else _uiState.value.activeViewerItem
                )
            }
            onDone(ok)
        }
    }
}
