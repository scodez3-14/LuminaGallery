package com.lumina.gallery.ui

import android.app.Application
import android.location.Geocoder
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lumina.gallery.Graph
import com.lumina.gallery.data.Album
import com.lumina.gallery.data.AlbumSort
import com.lumina.gallery.data.AppSettings
import com.lumina.gallery.data.GroupBy
import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.Memory
import com.lumina.gallery.ml.IndexProgress
import com.lumina.gallery.ml.MemoriesEngine
import com.lumina.gallery.ml.SmartState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@Immutable
sealed interface TimelineEntry {
    val key: Any

    @Immutable
    data class Header(override val key: String, val title: String, val subtitle: String, val firstIndex: Int, val count: Int) : TimelineEntry

    @Immutable
    data class Cell(val item: MediaItem, val index: Int) : TimelineEntry {
        override val key: Any get() = item.id
    }
}

@Immutable
data class Timeline(
    val entries: List<TimelineEntry> = emptyList(),
    val media: List<MediaItem> = emptyList(),
    /** For each entry position, the label shown in the fast-scroll bubble. */
    val scrollLabels: List<String> = emptyList(),
)

@Immutable
data class Place(val key: String, val lat: Double, val lon: Double, val name: String?, val items: List<MediaItem>)

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class MainViewModel(app: Application) : AndroidViewModel(app) {

    val repo = Graph.repo
    val store = Graph.settings
    val smart = Graph.smart

    val settings: StateFlow<AppSettings> = store.settings
    val loaded: StateFlow<Boolean> = repo.loaded
    val trash: StateFlow<List<MediaItem>> = repo.trash
    val smartState: StateFlow<SmartState> = smart.state
    val progress: StateFlow<IndexProgress> = smart.progress

    private val hidden = settings.map { it.hiddenAlbums }.distinctUntilChanged()

    /** All media in non-hidden albums, newest first. */
    val media: StateFlow<List<MediaItem>> = combine(repo.media, hidden) { list, h ->
        if (h.isEmpty()) list else list.filter { it.bucketId.toString() !in h }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favorites: StateFlow<Set<Long>> = combine(repo.media, settings.map { it.appFavorites }.distinctUntilChanged()) { list, app ->
        val s = HashSet<Long>()
        app.forEach { it.toLongOrNull()?.let(s::add) }
        list.forEach { if (it.systemFavorite) s += it.id }
        s as Set<Long>
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val albums: StateFlow<List<Album>> = combine(
        repo.albums,
        settings.map { Triple(it.albumSort, it.pinnedAlbums, it.hiddenAlbums) }.distinctUntilChanged()
    ) { list, (sort, pinned, h) ->
        val visible = list.filter { it.id.toString() !in h }
        val sorted = when (sort) {
            AlbumSort.Recent -> visible.sortedByDescending { it.latest }
            AlbumSort.Name -> visible.sortedBy { it.name.lowercase() }
            AlbumSort.Count -> visible.sortedByDescending { it.count }
        }
        sorted.sortedByDescending { it.id.toString() in pinned || it.relativePath.startsWith("DCIM/Camera") && it.id.toString() !in pinned && pinned.isEmpty() }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allAlbums: StateFlow<List<Album>> = repo.albums

    val timeline: StateFlow<Timeline> = combine(media, settings.map { it.groupBy }.distinctUntilChanged()) { list, g ->
        buildTimeline(list, g)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, Timeline())

    private val memorySeed = MutableStateFlow(0)

    val memories: StateFlow<List<Memory>> = combine(
        media.debounce(300), smart.state, memorySeed, settings.map { it.memoriesEnabled }.distinctUntilChanged()
    ) { m, s, seed, enabled -> Quad(m, s, seed, enabled) }
        .debounce(250)
        .mapLatest { (m, s, seed, enabled) ->
            if (!enabled) emptyList() else withContext(Dispatchers.Default) {
                runCatching {
                    MemoriesEngine.build(
                        all = m,
                        labelsByMedia = s.labelsByMedia,
                        mediaByPerson = s.mediaByPerson.filterKeys { id -> s.persons.any { it.id == id && !it.hidden } },
                        personNames = s.persons.associate { it.id to it.name },
                        faceCountByMedia = s.faceCountByMedia,
                        seedOffset = seed,
                    )
                }.getOrDefault(emptyList())
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val placeNames = MutableStateFlow<Map<String, String>>(emptyMap())

    val places: StateFlow<List<Place>> = combine(media, smart.state, placeNames) { m, s, names ->
        if (s.locations.isEmpty()) return@combine emptyList()
        val byId = m.associateBy { it.id }
        s.locations.entries.mapNotNull { (id, ll) -> byId[id]?.let { it to ll } }
            .groupBy { (_, ll) -> "${(ll.first * 5).roundToInt()}:${(ll.second * 5).roundToInt()}" }
            .filter { it.value.size >= 3 }
            .map { (k, v) ->
                val lat = v.map { it.second.first }.average()
                val lon = v.map { it.second.second }.average()
                Place(k, lat, lon, names[k], v.map { it.first }.sortedByDescending { it.date })
            }
            .sortedByDescending { it.items.size }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        repo.start()
        viewModelScope.launch {
            // keep AI index in sync with the library
            repo.version.collect { v -> if (v > 0) smart.schedule() }
        }
        viewModelScope.launch {
            places.debounce(1500).collect { resolvePlaceNames(it) }
        }
    }

    fun shuffleMemories() {
        memorySeed.value = memorySeed.value + 1
    }

    fun updateSettings(block: (AppSettings) -> AppSettings) = store.update(block)

    private val geocodeInFlight = HashSet<String>()

    private fun resolvePlaceNames(list: List<Place>) {
        if (!Geocoder.isPresent()) return
        val gc = Geocoder(getApplication(), Locale.getDefault())
        list.take(24).filter { it.name == null && geocodeInFlight.add(it.key) }.forEach { p ->
            if (Build.VERSION.SDK_INT >= 33) {
                gc.getFromLocation(p.lat, p.lon, 1) { res ->
                    val a = res.firstOrNull() ?: return@getFromLocation
                    val name = a.locality ?: a.subAdminArea ?: a.adminArea ?: a.countryName ?: return@getFromLocation
                    placeNames.value = placeNames.value + (p.key to name)
                }
            } else {
                viewModelScope.launch(Dispatchers.IO) {
                    @Suppress("DEPRECATION")
                    val a = runCatching { gc.getFromLocation(p.lat, p.lon, 1)?.firstOrNull() }.getOrNull() ?: return@launch
                    val name = a.locality ?: a.adminArea ?: a.countryName ?: return@launch
                    placeNames.value = placeNames.value + (p.key to name)
                }
            }
        }
    }

    // ------------------------------------------------------------------ search

    @Immutable
    data class SearchSuggestions(
        val things: List<String>, val people: List<Pair<Long, String>>, val albums: List<String>, val years: List<String>,
    )

    fun suggestions(): SearchSuggestions {
        val s = smart.state.value
        val years = media.value.asSequence().map { Instant.ofEpochMilli(it.date).atZone(ZoneId.systemDefault()).year }
            .distinct().sortedDescending().take(8).map { it.toString() }.toList()
        return SearchSuggestions(
            things = s.labelGroups.take(18).map { it.label },
            people = s.persons.filter { it.name != null && !it.hidden }.map { it.id to it.name!! },
            albums = albums.value.take(10).map { it.name },
            years = years,
        )
    }

    suspend fun search(query: String): List<MediaItem> = withContext(Dispatchers.Default) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return@withContext emptyList()
        val tokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
        val s = smart.state.value
        val favs = favorites.value
        val personNameById = s.persons.associate { it.id to (it.name?.lowercase() ?: "") }
        val zone = ZoneId.systemDefault()
        media.value.filter { m ->
            val labels = s.labelsByMedia[m.id]
            val persons = s.personsByMedia[m.id]
            val dt = Instant.ofEpochMilli(m.date).atZone(zone)
            tokens.all { t ->
                m.name.lowercase().contains(t) ||
                    m.bucketName.lowercase().contains(t) ||
                    (labels?.any { it.lowercase().startsWith(t) || it.lowercase().contains(t) && t.length > 3 } == true) ||
                    (persons?.any { personNameById[it]?.contains(t) == true } == true) ||
                    dt.year.toString() == t ||
                    dt.month.getDisplayName(TextStyle.FULL, Locale.getDefault()).lowercase().startsWith(t) ||
                    (t.startsWith("video") && m.isVideo) ||
                    (t.startsWith("photo") && !m.isVideo) ||
                    (t.startsWith("screenshot") && m.isScreenshot) ||
                    (t.startsWith("fav") && m.id in favs) ||
                    (t.startsWith("selfie") && m.bucketName.contains("selfie", true)) ||
                    (t == "gif" && m.isGif) ||
                    ((t == "people" || t == "person" || t == "faces") && (s.faceCountByMedia[m.id] ?: 0) > 0)
            }
        }
    }

    companion object {
        private val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM")
        private val dayYearFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
        private val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy")
        private val shortFmt = DateTimeFormatter.ofPattern("MMM yyyy")

        fun buildTimeline(list: List<MediaItem>, groupBy: GroupBy): Timeline {
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val entries = ArrayList<TimelineEntry>(list.size + list.size / 8)
            val labels = ArrayList<String>(list.size + list.size / 8)
            var currentKey: String? = null
            var headerPos = -1
            var headerCount = 0
            var headerTitle = ""
            var headerFirst = 0
            fun closeHeader() {
                if (headerPos >= 0) {
                    val h = entries[headerPos] as TimelineEntry.Header
                    entries[headerPos] = h.copy(count = headerCount, subtitle = "$headerCount item${if (headerCount == 1) "" else "s"}")
                }
            }
            list.forEachIndexed { i, m ->
                val d = Instant.ofEpochMilli(m.date).atZone(zone).toLocalDate()
                val bubble = shortFmt.format(d)
                if (groupBy != GroupBy.None) {
                    val key = when (groupBy) {
                        GroupBy.Day -> d.toString()
                        GroupBy.Month -> "${d.year}-${d.monthValue}"
                        GroupBy.Year -> d.year.toString()
                        GroupBy.None -> ""
                    }
                    if (key != currentKey) {
                        closeHeader()
                        currentKey = key
                        headerTitle = when (groupBy) {
                            GroupBy.Day -> when {
                                d == today -> "Today"
                                d == today.minusDays(1) -> "Yesterday"
                                d.year == today.year -> dayFmt.format(d)
                                else -> dayYearFmt.format(d)
                            }
                            GroupBy.Month -> if (d.year == today.year && d.month == today.month) "This month" else monthFmt.format(d)
                            GroupBy.Year -> if (d.year == today.year) "This year" else d.year.toString()
                            GroupBy.None -> ""
                        }
                        headerPos = entries.size
                        headerCount = 0
                        headerFirst = i
                        entries += TimelineEntry.Header("h-$key", headerTitle, "", headerFirst, 0)
                        labels += bubble
                    }
                    headerCount++
                }
                entries += TimelineEntry.Cell(m, i)
                labels += bubble
            }
            closeHeader()
            return Timeline(entries, list, labels)
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
