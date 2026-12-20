package com.lumina.gallery.ml

import com.lumina.gallery.data.MediaItem
import com.lumina.gallery.data.Memory
import com.lumina.gallery.data.MemoryKind
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.random.Random

/** Builds "memories" (Google-Photos-style) from capture dates, faces, places and on-device labels. */
object MemoriesEngine {

    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val monthYear = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")

    private val labelTitles = linkedMapOf(
        "Beach" to "Beach days", "Sea" to "By the sea", "Lake" to "Lakeside", "Snow" to "Winter wonderland",
        "Mountain" to "Into the mountains", "Food" to "Tasty moments", "Cake" to "Something sweet",
        "Dog" to "Good dog", "Cat" to "Cat moments", "Pet" to "Furry friends", "Flower" to "In bloom",
        "Party" to "Celebrations", "Christmas" to "Holiday cheer", "Sunset" to "Golden hours",
        "Sky" to "Under open skies", "Skyscraper" to "City lights", "Car" to "On the road",
        "Bridge" to "Places & paths", "Selfie" to "Selfie stories", "Smile" to "Smiles", "Plant" to "Green escapes",
    )

    fun build(
        all: List<MediaItem>,
        labelsByMedia: Map<Long, List<String>>,
        mediaByPerson: Map<Long, List<Long>>,
        personNames: Map<Long, String?>,
        faceCountByMedia: Map<Long, Int>,
        seedOffset: Int = 0,
        today: LocalDate = LocalDate.now(),
    ): List<Memory> {
        val media = all.filter { !it.isScreenshot && it.date > 0 }
        if (media.size < 8) return emptyList()
        val rnd = Random(today.year * 1000 + today.dayOfYear + seedOffset * 7919)
        val dates = HashMap<Long, LocalDate>(media.size * 2)
        media.forEach { dates[it.id] = Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() }
        val out = ArrayList<Memory>()

        // ---- On this day / years ago
        val byYear = media.filter { m ->
            val d = dates[m.id]!!
            d.year < today.year && abs(d.withYear(today.year).dayOfYear - today.dayOfYear) <= 2
        }.groupBy { dates[it.id]!!.year }
        byYear.entries.sortedByDescending { it.key }.forEach { (year, items) ->
            if (items.size >= 3) {
                val n = today.year - year
                out += Memory(
                    key = "otd-$year",
                    title = if (n == 1) "1 year ago" else "$n years ago",
                    subtitle = "On this day · ${dayMonth.format(today)} $year",
                    kind = MemoryKind.OnThisDay,
                    items = curate(items, faceCountByMedia, 40, rnd),
                )
            }
        }

        // ---- This week, years ago (wider window) if no exact day
        if (byYear.isEmpty()) {
            val week = media.filter { m ->
                val d = dates[m.id]!!
                d.year < today.year && abs(d.dayOfYear - today.dayOfYear) <= 6
            }
            if (week.size >= 6) {
                out += Memory(
                    "week", "This week, years ago", "Around ${dayMonth.format(today)}",
                    MemoryKind.YearsAgo, curate(week, faceCountByMedia, 40, rnd)
                )
            }
        }

        // ---- Events & trips (clusters in time)
        val events = clusterEvents(media.sortedBy { it.date })
        val goodEvents = events.filter { it.size >= 18 }
        val trips = goodEvents.filter { ev ->
            val days = java.time.temporal.ChronoUnit.DAYS.between(dates[ev.first().id], dates[ev.last().id])
            days >= 1
        }
        trips.shuffled(rnd).take(4).forEach { ev ->
            val start = dates[ev.first().id]!!
            val end = dates[ev.last().id]!!
            val isWeekend = start.dayOfWeek in setOf(DayOfWeek.FRIDAY, DayOfWeek.SATURDAY) &&
                java.time.temporal.ChronoUnit.DAYS.between(start, end) <= 2
            val labelTitle = dominantLabelTitle(ev, labelsByMedia)
            val title = when {
                labelTitle != null -> labelTitle
                isWeekend -> "A weekend to remember"
                else -> "Trip to remember"
            }
            val range = if (start.month == end.month) "${start.dayOfMonth}–${end.dayOfMonth} ${start.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} ${start.year}"
            else "${dayMonth.format(start)} – ${dayMonth.format(end)} ${end.year}"
            out += Memory(
                "trip-${ev.first().id}", title, range,
                if (isWeekend) MemoryKind.Weekend else MemoryKind.Trip,
                curate(ev, faceCountByMedia, 45, rnd)
            )
        }
        // single-day highlights
        goodEvents.filter { it !in trips }.shuffled(rnd).take(2).forEach { ev ->
            val d = dates[ev.first().id]!!
            val labelTitle = dominantLabelTitle(ev, labelsByMedia)
            out += Memory(
                "day-${ev.first().id}", labelTitle ?: "A day to remember",
                "${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())}, ${dayMonth.format(d)} ${d.year}",
                MemoryKind.Trip, curate(ev, faceCountByMedia, 30, rnd)
            )
        }

        // ---- Recent highlights
        val monthAgo = today.minusDays(30)
        val recent = media.filter { dates[it.id]!!.isAfter(monthAgo) }
        if (recent.size >= 12) {
            out += Memory(
                "recent", "Recent highlights", "Your last 30 days",
                MemoryKind.RecentHighlights, curate(recent, faceCountByMedia, 40, rnd)
            )
        }

        // ---- People spotlight
        val people = mediaByPerson.entries.filter { it.value.size >= 6 }
            .sortedByDescending { (if (personNames[it.key] != null) 10000 else 0) + it.value.size }
            .take(5)
        if (people.isNotEmpty()) {
            val byId = media.associateBy { it.id }
            val pick = people[rnd.nextInt(people.size)]
            val items = pick.value.mapNotNull { byId[it] }
            if (items.size >= 6) {
                val name = personNames[pick.key]
                out += Memory(
                    "person-${pick.key}", if (name != null) "Moments with $name" else "A familiar face",
                    "${items.size} photos together", MemoryKind.Person,
                    curate(items, faceCountByMedia, 40, rnd)
                )
            }
        }

        // ---- Rediscover a month (older than a year)
        val months = media.filter { dates[it.id]!!.isBefore(today.minusMonths(11)) }
            .groupBy { dates[it.id]!!.withDayOfMonth(1) }
            .filter { it.value.size >= 10 }
        if (months.isNotEmpty()) {
            val keys = months.keys.toList()
            val k = keys[rnd.nextInt(keys.size)]
            out += Memory(
                "rediscover-$k", "Rediscover ${k.month.getDisplayName(TextStyle.FULL, Locale.getDefault())}",
                monthYear.format(k), MemoryKind.Rediscover, curate(months[k]!!, faceCountByMedia, 40, rnd)
            )
        }

        // ---- Seasons
        val currentSeason = seasonKey(today)
        val seasons = media.groupBy { seasonKey(dates[it.id]!!) }
            .filter { it.value.size >= 25 && it.key != currentSeason }
        if (seasons.isNotEmpty()) {
            val keys = seasons.keys.toList()
            val k = keys[rnd.nextInt(keys.size)]
            out += Memory(
                "season-${k.first}-${k.second}", "${k.second} ${k.first}", "A season in pictures",
                MemoryKind.Season, curate(seasons[k]!!, faceCountByMedia, 40, rnd)
            )
        }

        return out.distinctBy { it.key }.filter { it.items.size >= 3 }
    }

    private fun seasonKey(d: LocalDate): Pair<Int, String> = when (d.monthValue) {
        12 -> (d.year + 1) to "Winter"
        1, 2 -> d.year to "Winter"
        3, 4, 5 -> d.year to "Spring"
        6, 7, 8 -> d.year to "Summer"
        else -> d.year to "Autumn"
    }

    private fun dominantLabelTitle(items: List<MediaItem>, labels: Map<Long, List<String>>): String? {
        if (labels.isEmpty()) return null
        val counts = HashMap<String, Int>()
        items.forEach { m -> labels[m.id]?.forEach { counts[it] = (counts[it] ?: 0) + 1 } }
        return labelTitles.entries.firstOrNull { (label, _) -> (counts[label] ?: 0) >= items.size * 0.25 }?.value
    }

    /** Splits a date-ascending list into bursts separated by > 5h gaps (trips allow overnight gaps). */
    private fun clusterEvents(sorted: List<MediaItem>): List<List<MediaItem>> {
        val out = ArrayList<List<MediaItem>>()
        var cur = ArrayList<MediaItem>()
        for (m in sorted) {
            if (cur.isNotEmpty() && m.date - cur.last().date > 14 * 3600_000L) {
                out += cur; cur = ArrayList()
            }
            cur += m
        }
        if (cur.isNotEmpty()) out += cur
        // trim too-long clusters (continuous everyday shooting) into week-sized chunks
        return out.flatMap { ev ->
            if (ev.last().date - ev.first().date > 7 * 86400_000L) ev.chunked(maxOf(18, ev.size / 4)) else listOf(ev)
        }
    }

    /** Pick a pleasant, time-spread subset: skip near-duplicate bursts, favour faces, keep chronology. */
    fun curate(items: List<MediaItem>, faces: Map<Long, Int>, max: Int, rnd: Random): List<MediaItem> {
        val sorted = items.sortedBy { it.date }
        val deduped = ArrayList<MediaItem>()
        for (m in sorted) {
            val last = deduped.lastOrNull()
            if (last != null && m.date - last.date < 2500 && !m.isVideo) {
                // keep the one with more faces
                if ((faces[m.id] ?: 0) > (faces[last.id] ?: 0)) deduped[deduped.size - 1] = m
                continue
            }
            deduped += m
        }
        if (deduped.size <= max) return deduped
        val step = deduped.size.toFloat() / max
        val picked = ArrayList<MediaItem>(max)
        for (i in 0 until max) {
            val from = (i * step).toInt()
            val to = minOf(deduped.size, ((i + 1) * step).toInt().coerceAtLeast(from + 1))
            val window = deduped.subList(from, to)
            picked += window.maxByOrNull { (faces[it.id] ?: 0) * 2 + rnd.nextInt(3) } ?: window.first()
        }
        return picked
    }
}
