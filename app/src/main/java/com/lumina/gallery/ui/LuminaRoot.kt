package com.lumina.gallery.ui

import android.app.Activity
import android.content.IntentSender
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lumina.gallery.data.Album
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.Memory
import com.lumina.gallery.data.MemoryKind
import com.lumina.gallery.data.Person
import com.lumina.gallery.ui.components.FloatingGlassNavBar
import com.lumina.gallery.ui.components.GlassChip
import com.lumina.gallery.ui.components.GlassSurface
import com.lumina.gallery.ui.components.LocalHazeState
import com.lumina.gallery.ui.components.MainTab
import com.lumina.gallery.ui.components.SelectionGlassBar
import com.lumina.gallery.ui.components.accentGlow
import com.lumina.gallery.ui.screens.AlbumsScreen
import com.lumina.gallery.ui.screens.CollectionScreen
import com.lumina.gallery.ui.screens.ExploreScreen
import com.lumina.gallery.ui.screens.MemoryPlayerScreen
import com.lumina.gallery.ui.screens.PhotosScreen
import com.lumina.gallery.ui.screens.SearchScreen
import com.lumina.gallery.ui.screens.SettingsScreen
import com.lumina.gallery.ui.screens.ViewerScreen
import com.lumina.gallery.ui.theme.LocalLuminaColors
import dev.chrisbanes.haze.HazeState

sealed interface CollectionRoute {
    data class AlbumDetail(val album: Album) : CollectionRoute
    data class PersonDetail(val personId: Long) : CollectionRoute
    data class LabelDetail(val label: String) : CollectionRoute
    data class PlaceDetail(val place: Place) : CollectionRoute
    data class MemoryDetail(val memory: Memory) : CollectionRoute
    data object Favorites : CollectionRoute
    data object Videos : CollectionRoute
    data object Screenshots : CollectionRoute
    data object Trash : CollectionRoute
}

data class ViewerPayload(val items: List<MediaItem>, val index: Int)

@Composable
fun LuminaRoot(
    vm: MainViewModel,
    hasPermission: Boolean,
    isPickerMode: Boolean,
    locked: Boolean,
    onRequestPermissions: () -> Unit,
    onUnlockRequest: () -> Unit,
    onPickResult: (MediaItem) -> Unit,
) {
    val c = LocalLuminaColors.current
    val ctx = LocalContext.current
    val settings by vm.settings.collectAsState()
    val media by vm.media.collectAsState()
    val timeline by vm.timeline.collectAsState()
    val albums by vm.albums.collectAsState()
    val allAlbums by vm.allAlbums.collectAsState()
    val favorites by vm.favorites.collectAsState()
    val trash by vm.trash.collectAsState()
    val memories by vm.memories.collectAsState()
    val smart by vm.smartState.collectAsState()
    val progress by vm.progress.collectAsState()
    val places by vm.places.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.Photos) }
    var collection by remember { mutableStateOf<CollectionRoute?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var viewer by remember { mutableStateOf<ViewerPayload?>(null) }
    var activeMemory by remember { mutableStateOf<Memory?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val intentSenderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            vm.repo.scheduleReload(150)
            selectedIds = emptySet()
        }
    }

    fun launchSender(sender: IntentSender?) {
        if (sender != null) {
            intentSenderLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    fun toggleFavorite(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val allFav = items.all { it.id in favorites }
        val newFav = !allFav
        // Instant local update so UI feels zero-latency
        vm.updateSettings { st ->
            val ids = items.map { it.id.toString() }.toSet()
            st.copy(appFavorites = if (newFav) st.appFavorites + ids else st.appFavorites - ids)
        }
        // Also sync with MediaStore system favorite if supported
        val sender = MediaActions.createFavoriteIntentSender(ctx, items, newFav)
        if (sender != null) launchSender(sender)
    }

    fun deleteItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        val sender = if (settings.useTrash) {
            MediaActions.createTrashIntentSender(ctx, items, true)
        } else {
            MediaActions.createDeleteIntentSender(ctx, items)
        }
        if (sender != null) {
            launchSender(sender)
        } else {
            Toast.makeText(ctx, "Unable to delete selected items", Toast.LENGTH_SHORT).show()
        }
    }

    fun openItem(list: List<MediaItem>, index: Int) {
        val item = list.getOrNull(index) ?: return
        if (isPickerMode) {
            onPickResult(item)
            return
        }
        if (selectedIds.isNotEmpty()) {
            selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
        } else {
            viewer = ViewerPayload(list, index)
        }
    }

    fun toggleSelect(item: MediaItem) {
        if (isPickerMode) {
            onPickResult(item)
            return
        }
        selectedIds = if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
    }

    // Predictive back handling
    BackHandler(enabled = activeMemory != null || viewer != null || showSettings || collection != null || selectedIds.isNotEmpty()) {
        when {
            activeMemory != null -> activeMemory = null
            viewer != null -> viewer = null
            showSettings -> showSettings = false
            selectedIds.isNotEmpty() -> selectedIds = emptySet()
            collection != null -> collection = null
        }
    }

    val hazeState = remember { HazeState() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .then(if (settings.showAmbientBackground) Modifier.accentGlow(c.accent, if (c.isDark) 0.14f else 0.08f) else Modifier)
    ) {
        when {
            locked -> LockScreen(onUnlock = onUnlockRequest)
            !hasPermission -> PermissionScreen(onGrant = onRequestPermissions)
            else -> {
                CompositionLocalProvider(LocalHazeState provides hazeState) {
                    Box(Modifier.fillMaxSize()) {
                        // Main content layer
                        when {
                            showSettings -> {
                                SettingsScreen(
                                    settings = settings,
                                    allAlbums = allAlbums,
                                    indexedCount = smart.indexedCount,
                                    totalCount = media.size,
                                    onUpdate = vm::updateSettings,
                                    onRecluster = { vm.smart.recluster() },
                                    onResetIndex = { vm.smart.resetIndex() },
                                    onResetSettings = { vm.store.reset() },
                                    onBack = { showSettings = false },
                                )
                            }
                            collection != null -> {
                                val route = collection!!
                                val mediaById = remember(media) { media.associateBy { it.id } }
                                val (title, subtitle, items, personObj, isTrash) = when (route) {
                                    is CollectionRoute.AlbumDetail -> {
                                        val list = media.filter { it.bucketId == route.album.id }
                                        ColInfo(route.album.name, "${list.size} items · ${route.album.relativePath}", list, null, false)
                                    }
                                    is CollectionRoute.PersonDetail -> {
                                        val p = smart.persons.firstOrNull { it.id == route.personId }
                                        val list = smart.mediaByPerson[route.personId].orEmpty().mapNotNull { mediaById[it] }.sortedByDescending { it.date }
                                        ColInfo(p?.name ?: "Person #${route.personId}", "${list.size} photos", list, p, false)
                                    }
                                    is CollectionRoute.LabelDetail -> {
                                        val list = media.filter { smart.labelsByMedia[it.id]?.contains(route.label) == true }
                                        ColInfo(route.label, "${list.size} items", list, null, false)
                                    }
                                    is CollectionRoute.PlaceDetail -> {
                                        val name = route.place.name ?: String.format("%.2f, %.2f", route.place.lat, route.place.lon)
                                        ColInfo(name, "${route.place.items.size} photos", route.place.items, null, false)
                                    }
                                    is CollectionRoute.MemoryDetail -> {
                                        ColInfo(route.memory.title, route.memory.subtitle, route.memory.items, null, false)
                                    }
                                    CollectionRoute.Favorites -> {
                                        val list = media.filter { it.id in favorites }
                                        ColInfo("Favorites", "${list.size} items", list, null, false)
                                    }
                                    CollectionRoute.Videos -> {
                                        val list = media.filter { it.isVideo }
                                        ColInfo("Videos", "${list.size} videos", list, null, false)
                                    }
                                    CollectionRoute.Screenshots -> {
                                        val list = media.filter { it.isScreenshot }
                                        ColInfo("Screenshots", "${list.size} screenshots", list, null, false)
                                    }
                                    CollectionRoute.Trash -> {
                                        ColInfo("Trash", "${trash.size} items", trash, null, true)
                                    }
                                }
                                CollectionScreen(
                                    title = title,
                                    subtitle = subtitle,
                                    items = items,
                                    favorites = favorites,
                                    selectedIds = selectedIds,
                                    person = personObj,
                                    isTrash = isTrash,
                                    onBack = { collection = null; selectedIds = emptySet() },
                                    onItemClick = { idx, _ -> openItem(items, idx) },
                                    onItemLongClick = ::toggleSelect,
                                    onColumnsChange = { cols -> vm.updateSettings { it.copy(gridColumns = cols) } },
                                    onPlaySlideshow = if (items.size >= 3) {
                                        {
                                            activeMemory = Memory("col-$title", title, subtitle ?: "", MemoryKind.RecentHighlights, items.take(40))
                                        }
                                    } else null,
                                    onRenamePerson = personObj?.let { p -> { name -> vm.smart.rename(p.id, name) } },
                                    onHidePerson = personObj?.let { p ->
                                        {
                                            vm.smart.setHidden(p.id, true)
                                            collection = null
                                        }
                                    },
                                    onRestoreAllTrash = if (isTrash) {
                                        { launchSender(MediaActions.createTrashIntentSender(ctx, trash, false)) }
                                    } else null,
                                )
                            }
                            else -> {
                                AnimatedContent(
                                    targetState = currentTab,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "tabs",
                                ) { tab ->
                                    when (tab) {
                                        MainTab.Photos -> PhotosScreen(
                                            timeline = timeline,
                                            memories = memories,
                                            favorites = favorites,
                                            selectedIds = selectedIds,
                                            onItemClick = { idx, _ -> openItem(timeline.media, idx) },
                                            onItemLongClick = ::toggleSelect,
                                            onMemoryClick = { mem -> activeMemory = mem },
                                            onShuffleMemories = { vm.shuffleMemories() },
                                            onColumnsChange = { cols -> vm.updateSettings { it.copy(gridColumns = cols) } },
                                            onOpenSettings = { showSettings = true },
                                        )
                                        MainTab.Albums -> AlbumsScreen(
                                            albums = albums,
                                            favoriteCount = favorites.size,
                                            videoCount = media.count { it.isVideo },
                                            screenshotCount = media.count { it.isScreenshot },
                                            trashCount = trash.size,
                                            onOpenAlbum = { collection = CollectionRoute.AlbumDetail(it) },
                                            onOpenFavorites = { collection = CollectionRoute.Favorites },
                                            onOpenVideos = { collection = CollectionRoute.Videos },
                                            onOpenScreenshots = { collection = CollectionRoute.Screenshots },
                                            onOpenTrash = { collection = CollectionRoute.Trash },
                                            onTogglePin = { id ->
                                                vm.updateSettings { st ->
                                                    val k = id.toString()
                                                    st.copy(pinnedAlbums = if (k in st.pinnedAlbums) st.pinnedAlbums - k else st.pinnedAlbums + k)
                                                }
                                            },
                                            onHideAlbum = { id ->
                                                vm.updateSettings { st -> st.copy(hiddenAlbums = st.hiddenAlbums + id.toString()) }
                                            },
                                            onCycleSort = { sort -> vm.updateSettings { it.copy(albumSort = sort) } },
                                            onOpenSettings = { showSettings = true },
                                        )
                                        MainTab.Explore -> ExploreScreen(
                                            media = media,
                                            memories = memories,
                                            smart = smart,
                                            progress = progress,
                                            places = places,
                                            onMemoryClick = { activeMemory = it },
                                            onShuffleMemories = { vm.shuffleMemories() },
                                            onPersonClick = { collection = CollectionRoute.PersonDetail(it.id) },
                                            onLabelClick = { collection = CollectionRoute.LabelDetail(it.label) },
                                            onPlaceClick = { collection = CollectionRoute.PlaceDetail(it) },
                                            onTriggerIndex = { vm.smart.schedule(replace = true) },
                                            onOpenSettings = { showSettings = true },
                                        )
                                        MainTab.Search -> SearchScreen(
                                            vm = vm,
                                            favorites = favorites,
                                            selectedIds = selectedIds,
                                            onOpenResult = { items, idx -> openItem(items, idx) },
                                            onItemLongClick = ::toggleSelect,
                                            onColumnsChange = { cols -> vm.updateSettings { it.copy(gridColumns = cols) } },
                                        )
                                    }
                                }
                            }
                        }

                        // Floating bottom glass bar (Nav or Selection)
                        AnimatedVisibility(
                            visible = !showSettings && collection == null && selectedIds.isEmpty(),
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            FloatingGlassNavBar(current = currentTab, onSelect = { currentTab = it })
                        }

                        AnimatedVisibility(
                            visible = selectedIds.isNotEmpty() && !showSettings,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                            modifier = Modifier.align(Alignment.BottomCenter),
                        ) {
                            val selectedItems = remember(selectedIds, media) { media.filter { it.id in selectedIds } }
                            SelectionGlassBar(
                                count = selectedIds.size,
                                onClear = { selectedIds = emptySet() },
                                onShare = { MediaActions.share(ctx, selectedItems) },
                                onFavorite = { toggleFavorite(selectedItems); selectedIds = emptySet() },
                                onDelete = { deleteItems(selectedItems) },
                            )
                        }
                    }
                }

                // Full-screen Photo/Video Viewer overlay
                AnimatedVisibility(
                    visible = viewer != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    viewer?.let { payload ->
                        ViewerScreen(
                            items = payload.items,
                            initialIndex = payload.index,
                            favorites = favorites,
                            smart = smart,
                            onBack = { viewer = null },
                            onToggleFavorite = { toggleFavorite(listOf(it)) },
                            onDelete = {
                                deleteItems(listOf(it))
                                if (payload.items.size <= 1) viewer = null
                            },
                            onJumpToPerson = { p ->
                                viewer = null
                                collection = CollectionRoute.PersonDetail(p.id)
                            },
                            onJumpToLabel = { label ->
                                viewer = null
                                collection = CollectionRoute.LabelDetail(label)
                            },
                        )
                    }
                }

                // Full-screen Story Memory Player overlay
                AnimatedVisibility(
                    visible = activeMemory != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    activeMemory?.let { mem ->
                        MemoryPlayerScreen(
                            memory = mem,
                            onClose = { activeMemory = null },
                            onViewAll = {
                                activeMemory = null
                                collection = CollectionRoute.MemoryDetail(mem)
                            },
                        )
                    }
                }
            }
        }
    }
}

private data class ColInfo(
    val title: String,
    val subtitle: String?,
    val items: List<MediaItem>,
    val person: Person?,
    val isTrash: Boolean,
)

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    val c = LocalLuminaColors.current
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        GlassSurface(shape = RoundedCornerShape(32.dp)) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(c.accent, c.accent2))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.height(18.dp))
                Text("Welcome to Lumina", style = MaterialTheme.typography.headlineSmall, color = c.textPrimary)
                Spacer(Modifier.height(10.dp))
                Text(
                    "Grant access to your photos and videos to browse smoothly, organize albums, and build private on-device memories & people groups.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(22.dp))
                GlassChip("Allow Photo Access", selected = true, icon = Icons.Rounded.AutoAwesome, onClick = onGrant)
            }
        }
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit) {
    val c = LocalLuminaColors.current
    Box(Modifier.fillMaxSize().padding(28.dp), contentAlignment = Alignment.Center) {
        GlassSurface(shape = RoundedCornerShape(32.dp)) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(c.accent, c.accent2))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Lock, null, tint = Color.White, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(16.dp))
                Text("Lumina is Locked", style = MaterialTheme.typography.titleLarge, color = c.textPrimary)
                Spacer(Modifier.height(8.dp))
                Text("Authenticate to view your private library.", style = MaterialTheme.typography.bodyMedium, color = c.textSecondary)
                Spacer(Modifier.height(20.dp))
                GlassChip("Unlock", selected = true, onClick = onUnlock)
            }
        }
    }
}
