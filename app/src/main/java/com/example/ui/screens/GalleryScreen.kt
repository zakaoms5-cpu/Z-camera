package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.ImageLoader
import coil.compose.rememberAsyncImagePainter
import coil.decode.VideoFrameDecoder
import com.example.R
import com.example.data.model.MediaItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ZBlue
import com.example.ui.viewmodel.GalleryTab
import com.example.ui.viewmodel.GalleryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(
    viewModel: GalleryViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val videoImageLoader = ImageLoader.Builder(context)
        .components { add(VideoFrameDecoder.Factory()) }
        .build()

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }

    state.activeViewerItem?.let { item ->
        MediaViewerScreen(
            item = item,
            exif = state.activeExif,
            onBack = { viewModel.closeViewer() },
            onToggleFavorite = { viewModel.toggleFavorite(item) },
            onShare = { viewModel.share(item) },
            onDelete = { viewModel.delete(item) }
        )
        return
    }

    BackHandler {
        if (state.selectedAlbumFilter != null) viewModel.selectAlbum(null)
        else onBack()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = state.selectedAlbumFilter ?: stringResource(R.string.gallery_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (state.selectedAlbumFilter != null) viewModel.selectAlbum(null)
                        else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.gallery_retry))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (state.selectedAlbumFilter == null) {
                val tabs = listOf(
                    GalleryTab.ALL to R.string.gallery_tab_all,
                    GalleryTab.PHOTOS to R.string.gallery_tab_photos,
                    GalleryTab.VIDEOS to R.string.gallery_tab_videos,
                    GalleryTab.ALBUMS to R.string.gallery_tab_albums,
                    GalleryTab.FAVORITES to R.string.gallery_tab_favorites
                )
                ScrollableTabRow(
                    selectedTabIndex = tabs.indexOfFirst { it.first == state.selectedTab }.coerceAtLeast(0),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = ZBlue,
                    edgePadding = 16.dp
                ) {
                    tabs.forEach { (tab, labelRes) ->
                        Tab(
                            selected = state.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            text = {
                                Text(
                                    text = stringResource(labelRes),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        )
                    }
                }
            }

            when {
                state.isLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = ZBlue)
                    }
                }
                state.error != null -> {
                    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(stringResource(R.string.gallery_error), style = MaterialTheme.typography.titleMedium)
                            Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            Button(onClick = { viewModel.refresh() }) {
                                Text(stringResource(R.string.gallery_retry))
                            }
                        }
                    }
                }
                state.selectedTab == GalleryTab.ALBUMS && state.selectedAlbumFilter == null -> {
                    if (state.albums.isEmpty()) {
                        EmptyGalleryState(isFavorites = false)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.albums) { album ->
                                Surface(
                                    onClick = { viewModel.selectAlbum(album.name) },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 2.dp
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(1.15f)
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (album.coverUri != null) {
                                                Image(
                                                    painter = rememberAsyncImagePainter(album.coverUri, imageLoader = videoImageLoader),
                                                    contentDescription = album.name,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                            } else {
                                                Icon(Icons.Outlined.FolderOpen, null, tint = ZBlue, modifier = Modifier.size(36.dp))
                                            }
                                        }
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(album.name, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                stringResource(R.string.gallery_items_count, album.count),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    val filtered = when {
                        state.selectedAlbumFilter != null -> state.items.filter { item ->
                            val album = when {
                                item.relativePath.contains("RAW", ignoreCase = true) -> "RAW"
                                item.relativePath.contains("Documents", ignoreCase = true) -> "Documents"
                                item.isVideo -> "Videos"
                                item.displayName.startsWith("ZPANO") -> "Panorama"
                                else -> "Camera"
                            }
                            album == state.selectedAlbumFilter
                        }
                        state.selectedTab == GalleryTab.PHOTOS -> state.items.filter { !it.isVideo }
                        state.selectedTab == GalleryTab.VIDEOS -> state.items.filter { it.isVideo }
                        state.selectedTab == GalleryTab.FAVORITES -> state.items.filter { it.isFavorite }
                        else -> state.items
                    }

                    if (filtered.isEmpty()) {
                        EmptyGalleryState(isFavorites = state.selectedTab == GalleryTab.FAVORITES)
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.uri.toString() }) { item ->
                                MediaGridCell(
                                    item = item,
                                    imageLoader = videoImageLoader,
                                    onClick = { viewModel.openViewer(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaGridCell(
    item: MediaItem,
    imageLoader: ImageLoader,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .testTag("gallery_item_${item.id}")
    ) {
        Image(
            painter = rememberAsyncImagePainter(model = item.uri, imageLoader = imageLoader),
            contentDescription = item.displayName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (item.isVideo) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(Icons.Outlined.PlayCircleOutline, null, tint = Color.White, modifier = Modifier.size(12.dp))
                val secs = (item.durationMs / 1000L)
                Text(
                    text = String.format("%d:%02d", secs / 60, secs % 60),
                    color = Color.White,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        if (item.isFavorite) {
            Icon(
                imageVector = Icons.Outlined.Favorite,
                contentDescription = null,
                tint = RecordRed,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(16.dp)
            )
        }
    }
}

@Composable
private fun EmptyGalleryState(isFavorites: Boolean) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(ZBlue.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isFavorites) Icons.Outlined.FavoriteBorder else Icons.Outlined.PhotoCamera,
                    contentDescription = null,
                    tint = ZBlue,
                    modifier = Modifier.size(32.dp)
                )
            }
            Text(
                text = stringResource(if (isFavorites) R.string.gallery_empty_fav_title else R.string.gallery_empty_title),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(if (isFavorites) R.string.gallery_empty_fav_body else R.string.gallery_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
