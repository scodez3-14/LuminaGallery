package com.lumina.gallery.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first

private val Context.dataStore by preferencesDataStore(name = "lumina_settings")

enum class ThemeMode(val label: String) { System("System"), Light("Light"), Dark("Dark"), Amoled("AMOLED Black") }
enum class GroupBy(val label: String) { Day("Day"), Month("Month"), Year("Year"), None("None") }
enum class AlbumSort(val label: String) { Recent("Most recent"), Name("Name"), Count("Item count") }
enum class GlassStyle(val label: String) { Clear("Clear"), Frosted("Frosted"), Tinted("Tinted"), Solid("Solid") }
enum class ViewerBackground(val label: String) { Black("Black"), Ambient("Ambient blur"), Theme("Theme") }
enum class GridShape(val label: String) { Square("Square"), Rounded("Rounded"), Squircle("Soft") }

@Immutable
data class AppSettings(
    // Appearance
    val themeMode: ThemeMode = ThemeMode.Dark,
    val accentIndex: Int = 0,
    val dynamicColor: Boolean = false,
    val glassStyle: GlassStyle = GlassStyle.Frosted,
    val blurRadius: Float = 28f,
    val glassTintAlpha: Float = 0.34f,
    val cornerRadius: Float = 26f,
    val showAmbientBackground: Boolean = true,
    val compactNavBar: Boolean = false,
    // Layout
    val gridColumns: Int = 4,
    val gridSpacing: Float = 2f,
    val gridShape: GridShape = GridShape.Square,
    val groupBy: GroupBy = GroupBy.Day,
    val showVideoDuration: Boolean = true,
    val showFavoriteBadge: Boolean = true,
    val albumSort: AlbumSort = AlbumSort.Recent,
    val albumColumns: Int = 2,
    val showFastScroller: Boolean = true,
    val pinchToZoomGrid: Boolean = true,
    // Viewer
    val viewerBackground: ViewerBackground = ViewerBackground.Ambient,
    val slideshowSeconds: Int = 4,
    val autoPlayVideos: Boolean = true,
    val muteVideos: Boolean = false,
    val loopVideos: Boolean = true,
    val doubleTapZoom: Float = 2.5f,
    val swipeToDismiss: Boolean = true,
    val keepScreenOn: Boolean = true,
    // Smart
    val aiEnabled: Boolean = true,
    val faceGrouping: Boolean = true,
    val indexOnlyCharging: Boolean = false,
    val faceSensitivity: Float = 0.58f,
    val memoriesEnabled: Boolean = true,
    // Privacy & behaviour
    val appLock: Boolean = false,
    val secureWindow: Boolean = false,
    val useTrash: Boolean = true,
    val confirmDelete: Boolean = true,
    val haptics: Boolean = true,
    val animations: Boolean = true,
    val hiddenAlbums: Set<String> = emptySet(),
    val pinnedAlbums: Set<String> = emptySet(),
    val appFavorites: Set<String> = emptySet(),
)

class SettingsStore(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object K {
        val theme = stringPreferencesKey("theme")
        val accent = intPreferencesKey("accent")
        val dynamic = booleanPreferencesKey("dynamic")
        val glass = stringPreferencesKey("glass")
        val blur = floatPreferencesKey("blur")
        val tint = floatPreferencesKey("tint")
        val corner = floatPreferencesKey("corner")
        val ambient = booleanPreferencesKey("ambient")
        val compactNav = booleanPreferencesKey("compactNav")
        val cols = intPreferencesKey("cols")
        val spacing = floatPreferencesKey("spacing")
        val shape = stringPreferencesKey("shape")
        val group = stringPreferencesKey("group")
        val dur = booleanPreferencesKey("dur")
        val favBadge = booleanPreferencesKey("favBadge")
        val albumSort = stringPreferencesKey("albumSort")
        val albumCols = intPreferencesKey("albumCols")
        val fastScroll = booleanPreferencesKey("fastScroll")
        val pinch = booleanPreferencesKey("pinch")
        val viewerBg = stringPreferencesKey("viewerBg")
        val slide = intPreferencesKey("slide")
        val autoPlay = booleanPreferencesKey("autoPlay")
        val mute = booleanPreferencesKey("mute")
        val loop = booleanPreferencesKey("loop")
        val dtz = floatPreferencesKey("dtz")
        val swipeDismiss = booleanPreferencesKey("swipeDismiss")
        val keepOn = booleanPreferencesKey("keepOn")
        val ai = booleanPreferencesKey("ai")
        val faces = booleanPreferencesKey("faces")
        val charging = booleanPreferencesKey("charging")
        val faceSens = floatPreferencesKey("faceSens")
        val memories = booleanPreferencesKey("memories")
        val lock = booleanPreferencesKey("lock")
        val secure = booleanPreferencesKey("secure")
        val trash = booleanPreferencesKey("trash")
        val confirm = booleanPreferencesKey("confirm")
        val haptics = booleanPreferencesKey("haptics")
        val anim = booleanPreferencesKey("anim")
        val hidden = stringSetPreferencesKey("hidden")
        val pinned = stringSetPreferencesKey("pinned")
        val favs = stringSetPreferencesKey("favs")
    }

    private inline fun <reified E : Enum<E>> Preferences.enum(key: Preferences.Key<String>, def: E): E =
        this[key]?.let { v -> runCatching { enumValueOf<E>(v) }.getOrNull() } ?: def

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = enum(K.theme, d.themeMode),
            accentIndex = this[K.accent] ?: d.accentIndex,
            dynamicColor = this[K.dynamic] ?: d.dynamicColor,
            glassStyle = enum(K.glass, d.glassStyle),
            blurRadius = this[K.blur] ?: d.blurRadius,
            glassTintAlpha = this[K.tint] ?: d.glassTintAlpha,
            cornerRadius = this[K.corner] ?: d.cornerRadius,
            showAmbientBackground = this[K.ambient] ?: d.showAmbientBackground,
            compactNavBar = this[K.compactNav] ?: d.compactNavBar,
            gridColumns = this[K.cols] ?: d.gridColumns,
            gridSpacing = this[K.spacing] ?: d.gridSpacing,
            gridShape = enum(K.shape, d.gridShape),
            groupBy = enum(K.group, d.groupBy),
            showVideoDuration = this[K.dur] ?: d.showVideoDuration,
            showFavoriteBadge = this[K.favBadge] ?: d.showFavoriteBadge,
            albumSort = enum(K.albumSort, d.albumSort),
            albumColumns = this[K.albumCols] ?: d.albumColumns,
            showFastScroller = this[K.fastScroll] ?: d.showFastScroller,
            pinchToZoomGrid = this[K.pinch] ?: d.pinchToZoomGrid,
            viewerBackground = enum(K.viewerBg, d.viewerBackground),
            slideshowSeconds = this[K.slide] ?: d.slideshowSeconds,
            autoPlayVideos = this[K.autoPlay] ?: d.autoPlayVideos,
            muteVideos = this[K.mute] ?: d.muteVideos,
            loopVideos = this[K.loop] ?: d.loopVideos,
            doubleTapZoom = this[K.dtz] ?: d.doubleTapZoom,
            swipeToDismiss = this[K.swipeDismiss] ?: d.swipeToDismiss,
            keepScreenOn = this[K.keepOn] ?: d.keepScreenOn,
            aiEnabled = this[K.ai] ?: d.aiEnabled,
            faceGrouping = this[K.faces] ?: d.faceGrouping,
            indexOnlyCharging = this[K.charging] ?: d.indexOnlyCharging,
            faceSensitivity = this[K.faceSens] ?: d.faceSensitivity,
            memoriesEnabled = this[K.memories] ?: d.memoriesEnabled,
            appLock = this[K.lock] ?: d.appLock,
            secureWindow = this[K.secure] ?: d.secureWindow,
            useTrash = this[K.trash] ?: d.useTrash,
            confirmDelete = this[K.confirm] ?: d.confirmDelete,
            haptics = this[K.haptics] ?: d.haptics,
            animations = this[K.anim] ?: d.animations,
            hiddenAlbums = this[K.hidden] ?: emptySet(),
            pinnedAlbums = this[K.pinned] ?: emptySet(),
            appFavorites = this[K.favs] ?: emptySet(),
        )
    }

    /** Loaded synchronously once at startup so the first frame already has the right theme. */
    private val initial: AppSettings = runBlocking {
        runCatching { context.dataStore.data.first().toSettings() }.getOrDefault(AppSettings())
    }

    val settings: StateFlow<AppSettings> = context.dataStore.data
        .map { it.toSettings() }
        .stateIn(scope, SharingStarted.Eagerly, initial)

    fun update(block: (AppSettings) -> AppSettings) {
        scope.launch {
            context.dataStore.edit { p ->
                val s = block(p.toSettings())
                p[K.theme] = s.themeMode.name
                p[K.accent] = s.accentIndex
                p[K.dynamic] = s.dynamicColor
                p[K.glass] = s.glassStyle.name
                p[K.blur] = s.blurRadius
                p[K.tint] = s.glassTintAlpha
                p[K.corner] = s.cornerRadius
                p[K.ambient] = s.showAmbientBackground
                p[K.compactNav] = s.compactNavBar
                p[K.cols] = s.gridColumns
                p[K.spacing] = s.gridSpacing
                p[K.shape] = s.gridShape.name
                p[K.group] = s.groupBy.name
                p[K.dur] = s.showVideoDuration
                p[K.favBadge] = s.showFavoriteBadge
                p[K.albumSort] = s.albumSort.name
                p[K.albumCols] = s.albumColumns
                p[K.fastScroll] = s.showFastScroller
                p[K.pinch] = s.pinchToZoomGrid
                p[K.viewerBg] = s.viewerBackground.name
                p[K.slide] = s.slideshowSeconds
                p[K.autoPlay] = s.autoPlayVideos
                p[K.mute] = s.muteVideos
                p[K.loop] = s.loopVideos
                p[K.dtz] = s.doubleTapZoom
                p[K.swipeDismiss] = s.swipeToDismiss
                p[K.keepOn] = s.keepScreenOn
                p[K.ai] = s.aiEnabled
                p[K.faces] = s.faceGrouping
                p[K.charging] = s.indexOnlyCharging
                p[K.faceSens] = s.faceSensitivity
                p[K.memories] = s.memoriesEnabled
                p[K.lock] = s.appLock
                p[K.secure] = s.secureWindow
                p[K.trash] = s.useTrash
                p[K.confirm] = s.confirmDelete
                p[K.haptics] = s.haptics
                p[K.anim] = s.animations
                p[K.hidden] = s.hiddenAlbums
                p[K.pinned] = s.pinnedAlbums
                p[K.favs] = s.appFavorites
            }
        }
    }

    fun reset() {
        scope.launch {
            context.dataStore.edit { p ->
                val keep = Triple(p[K.hidden], p[K.pinned], p[K.favs])
                p.clear()
                keep.first?.let { p[K.hidden] = it }
                keep.second?.let { p[K.pinned] = it }
                keep.third?.let { p[K.favs] = it }
            }
        }
    }
}
