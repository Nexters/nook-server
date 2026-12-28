package org.every.nook.api.application.recap

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Month

data class RecapTotals(val places: Int, val posts: Int, val archives: Int)

data class SavedPlace(val name: String, val area: String, val imageUrl: String)

data class FirstSave(
    val name: String,
    val area: String,
    val imageUrl: String,
    val savedOn: String,
    val moods: List<String>,
)

data class SavedPost(val title: String, val savedOn: String, val imageUrl: String)

data class BusyDay(val date: String, val places: Int)

data class PersonalRecap(
    val year: Int,
    val nickname: String,
    val totals: RecapTotals,
    val firstSave: FirstSave?,
    val months: List<List<Any>>,
    val hours: List<Int>,
    val busiestDay: BusyDay?,
    val hoods: List<List<Any>>,
    val hoodPlaces: List<SavedPlace>,
    val hoodPostImages: List<String>,
    val moods: List<List<Any>>,
    val savedPosts: List<SavedPost>,
    val placePhotos: List<String>,
)

data class SaveRow(
    val postId: Long,
    val title: String,
    val image: String,
    val time: LocalDateTime,
    val placeId: Long?,
    val place: SavedPlace,
    val tags: List<String>,
) {
    val district: String?
        get() = place.area.split(" ").firstOrNull { it.endsWith("구") || it.endsWith("군") }
}

interface PersonalRecapPort {
    fun pendingUsers(): List<Long>

    fun nickname(user: Long): String

    fun archives(user: Long): Int

    fun saves(user: Long): List<SaveRow>

    fun load(user: Long): PersonalRecap?

    fun store(user: Long, value: PersonalRecap)
}

class BuildPersonalRecap(private val port: PersonalRecapPort) {
    operator fun invoke(now: Instant) {
        require(now >= RecapPeriod.end)
        port.pendingUsers().forEach { user ->
            port.store(user, summarize(port.nickname(user), port.archives(user), port.saves(user)))
        }
    }
}

class GetPersonalRecap(private val port: PersonalRecapPort) {
    operator fun invoke(user: Long): PersonalRecap = port.load(user) ?: summarize(port.nickname(user), 0, emptyList())
}

private const val LIST_LIMIT = 10
private const val DISTRICT_LIMIT = 5
private const val HOURS = 24

private fun LocalDate.label() = "${monthValue}월 ${dayOfMonth}일"

private fun List<String>.ranking() = groupingBy { it }.eachCount().entries.sortedByDescending { it.value }

internal fun summarize(nickname: String, archives: Int, rows: List<SaveRow>): PersonalRecap {
    val places = rows.filter { it.placeId != null }.distinctBy { it.placeId }
    val posts = rows.distinctBy { it.postId }.asReversed()
    val districts = places.mapNotNull { it.district }.ranking()
    val top = districts.firstOrNull()?.key
    val local = rows.filter { top != null && it.district == top }.asReversed()
    val days = places.groupingBy { it.time.toLocalDate() }.eachCount()
    val months = places.groupingBy { it.time.monthValue }.eachCount()
    val hours = places.groupingBy { it.time.hour }.eachCount()
    return PersonalRecap(
        year = RecapPeriod.YEAR,
        nickname = nickname,
        totals = RecapTotals(places.size, posts.size, archives),
        firstSave = places.firstOrNull()?.run {
            FirstSave(place.name, place.area, place.imageUrl, time.toLocalDate().label(), tags)
        },
        months = months.keys.minOrNull()?.let { first ->
            (first..Month.DECEMBER.value).map { listOf("${it}월", months[it] ?: 0) }
        }.orEmpty(),
        hours = List(HOURS) { hours[it] ?: 0 },
        busiestDay = days.maxByOrNull { it.value }?.let { BusyDay(it.key.label(), it.value) },
        hoods = districts.take(DISTRICT_LIMIT).map { listOf(it.key, it.value) },
        hoodPlaces = local.distinctBy { it.placeId }.take(LIST_LIMIT).map { it.place },
        hoodPostImages = local.distinctBy { it.postId }.map { it.image }
            .filter { it.isNotBlank() }.take(DISTRICT_LIMIT),
        moods = places.flatMap { it.tags }.ranking().take(LIST_LIMIT).map { listOf(it.key, it.value) },
        savedPosts = posts.take(LIST_LIMIT).map { SavedPost(it.title, it.time.toLocalDate().label(), it.image) },
        placePhotos = places.map { it.place.imageUrl }.filter { it.isNotBlank() }.distinct().take(LIST_LIMIT),
    )
}
