package org.every.nook.api.application.discover

import org.every.nook.api.application.group.error.GroupNotFoundException
import org.every.nook.api.application.place.PlaceCategoryGroup
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.UUID

data class DiscoverTopic(val id: UUID, val title: String, val category: PlaceCategoryGroup, val placeCount: Int)

data class DiscoverTopicKey(val tag: String, val category: PlaceCategoryGroup)

data class DiscoverTopicMatch(
    val key: DiscoverTopicKey,
    val label: String,
    val postId: Long,
    val placeId: Long,
    val latestSave: Instant,
)

data class DiscoverTopicSnapshot(
    val id: UUID,
    val week: LocalDate,
    val key: DiscoverTopicKey,
    val title: String,
    val rank: Int,
    val postIds: List<Long>,
)

data class DiscoverCuration(
    val topic: DiscoverTopic,
    val posts: List<DiscoverCard>,
    val places: List<DiscoverPlace>,
    val nextOffset: Int?,
    val nextPlaceOffset: Int?,
)

interface DiscoverCurationPort {
    fun matches(): List<DiscoverTopicMatch>
    fun latest(): List<DiscoverTopicSnapshot>
    fun find(id: UUID): DiscoverTopicSnapshot?
    fun save(snapshots: List<DiscoverTopicSnapshot>)
}

class ListDiscoverCurationsUseCase(private val curations: DiscoverCurationPort) {
    operator fun invoke(): List<DiscoverTopic> {
        val currentMatches = curations.matches().groupBy(DiscoverTopicMatch::key)
        return curations.latest().mapNotNull { snapshot ->
            val candidates = snapshot.postIds.toSet()
            val places = currentMatches[snapshot.key].orEmpty()
                .filter { it.postId in candidates }.map(DiscoverTopicMatch::placeId).distinct()
            places.takeIf(List<Long>::isNotEmpty)?.let {
                DiscoverTopic(snapshot.id, snapshot.title, snapshot.key.category, places.size)
            }
        }
    }
}

class GetDiscoverCurationUseCase(private val curations: DiscoverCurationPort, private val read: DiscoverReadPort) {
    operator fun invoke(id: UUID, offset: Int, placeOffset: Int): DiscoverCuration {
        require(offset >= 0 && placeOffset >= 0)
        val snapshot = curations.find(id) ?: throw GroupNotFoundException()
        val candidates = snapshot.postIds.toSet()
        val matches = curations.matches().filter { it.key == snapshot.key && it.postId in candidates }
        val eligible = matches.mapTo(hashSetOf(), DiscoverTopicMatch::postId)
        val ids = snapshot.postIds.filter(eligible::contains)
        val window = ids.drop(offset).take(DISCOVER_PAGE_SIZE)
        val posts = read.cards(window).associateBy(DiscoverCard::id)
        val places = matches.map(DiscoverTopicMatch::placeId).distinct()
        val placeWindow = places.drop(placeOffset).take(DISCOVER_PAGE_SIZE)
        val placeCards = read.places(placeWindow).associateBy(DiscoverPlace::id)
        val end = offset.toLong() + DISCOVER_PAGE_SIZE
        val placeEnd = placeOffset.toLong() + DISCOVER_PAGE_SIZE
        return DiscoverCuration(
            DiscoverTopic(id, snapshot.title, snapshot.key.category, places.size),
            window.mapNotNull(posts::get),
            placeWindow.mapNotNull(placeCards::get),
            end.toInt().takeIf { end < ids.size },
            placeEnd.toInt().takeIf { placeEnd < places.size },
        )
    }
}

class GetDiscoverCurationPostUseCase(private val curations: DiscoverCurationPort, private val read: DiscoverReadPort) {
    operator fun invoke(id: UUID, postId: Long): DiscoverPost {
        curations.find(id)?.takeIf {
            postId in it.postIds && curations.matches().any { match -> match.key == it.key && match.postId == postId }
        } ?: throw GroupNotFoundException()
        return read.post(postId) ?: throw GroupNotFoundException()
    }
}

class RefreshDiscoverCurationsUseCase(private val port: DiscoverCurationPort, private val clock: Clock) {
    operator fun invoke() {
        val monday = LocalDate.ofInstant(clock.instant(), SEOUL)
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val matches = port.matches().groupBy(DiscoverTopicMatch::key)
        val prior = port.latest()
        val selected = if (prior.firstOrNull()?.week == monday) {
            prior
        } else {
            selectNewWeek(monday, matches, prior)
        }
        port.save(
            selected.map { snapshot ->
                val posts = matches[snapshot.key].orEmpty().sortedByDescending(DiscoverTopicMatch::latestSave)
                    .map(DiscoverTopicMatch::postId).distinct()
                snapshot.copy(postIds = posts)
            },
        )
    }

    private fun selectNewWeek(
        monday: LocalDate,
        matches: Map<DiscoverTopicKey, List<DiscoverTopicMatch>>,
        prior: List<DiscoverTopicSnapshot>,
    ): List<DiscoverTopicSnapshot> {
        val eligible = matches.filterValues { values ->
            values.map(DiscoverTopicMatch::placeId).distinct().size >= MINIMUM &&
                values.map(DiscoverTopicMatch::postId).distinct().size >= MINIMUM
        }
        val top = eligible.entries.sortedByDescending { (_, values) ->
            values.map(DiscoverTopicMatch::postId).distinct().size
        }.take(FIXED_COUNT).map { it.key }
        val previousRandom = prior.filter { it.week == monday.minusWeeks(1) && it.rank >= FIXED_COUNT }
            .map(DiscoverTopicSnapshot::key).toSet()
        val randomPool = eligible.keys.filterNot(top::contains).shuffled()
        val random = (randomPool.filterNot(previousRandom::contains) + randomPool.filter(previousRandom::contains))
            .take(RANDOM_COUNT)
        return (top + random).mapIndexed { rank, key ->
            DiscoverTopicSnapshot(
                UUID.randomUUID(),
                monday,
                key,
                matches.getValue(key).first().label,
                rank,
                emptyList(),
            )
        }
    }

    private companion object {
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
        const val MINIMUM = 10
        const val FIXED_COUNT = 2
        const val RANDOM_COUNT = 2
    }
}
