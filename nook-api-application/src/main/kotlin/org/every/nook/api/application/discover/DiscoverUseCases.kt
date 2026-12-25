package org.every.nook.api.application.discover

import org.every.nook.api.application.group.error.GroupNotFoundException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID
import kotlin.math.sqrt
import kotlin.random.Random

data class DiscoverCandidate(val postId: Long, val placeId: Long, val popularity: Long, val savedAt: Instant)

data class DiscoverCard(
    val id: Long,
    val title: String?,
    val authorIdentifier: String?,
    val thumbnailUrl: String?,
    val placeCount: Long,
)

data class DiscoverPlace(val id: Long, val name: String, val city: String?)

data class DiscoverPost(
    val card: DiscoverCard,
    val caption: String?,
    val places: List<DiscoverPlace>,
    val saverCount: Long,
)

data class DiscoverPage(val session: UUID, val items: List<DiscoverCard>, val nextOffset: Int?)

interface DiscoverReadPort {
    fun candidates(): List<DiscoverCandidate>
    fun cards(ids: List<Long>): List<DiscoverCard>
    fun post(id: Long): DiscoverPost?
    fun places(ids: List<Long>): List<DiscoverPlace>
}

interface DiscoverSessionPort {
    fun create(id: UUID, postIds: List<Long>, now: Instant, expiresAt: Instant)
    fun resume(id: UUID, now: Instant, expiresAt: Instant): List<Long>?
}

fun interface DiscoverPopularityPort {
    fun refresh(on: LocalDate)
}

class RefreshDiscoverPopularityUseCase(private val port: DiscoverPopularityPort, private val clock: Clock) {
    operator fun invoke() = port.refresh(LocalDate.ofInstant(clock.instant(), SEOUL))

    private companion object {
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
    }
}

class GetDiscoverPostUseCase(private val read: DiscoverReadPort) {
    operator fun invoke(id: Long): DiscoverPost = read.post(id) ?: throw GroupNotFoundException()
}

class GetDiscoverRecommendationsUseCase(
    private val read: DiscoverReadPort,
    private val sessions: DiscoverSessionPort,
    private val clock: Clock,
) {
    operator fun invoke(sessionId: UUID?, offset: Int): DiscoverPage {
        require(offset >= 0 && (sessionId != null || offset == 0))
        val now = clock.instant()
        val expiresAt = now.plus(SESSION_MINUTES, ChronoUnit.MINUTES)
        val id = sessionId ?: UUID.randomUUID()
        val ids = if (sessionId == null) {
            pickDiscoverPosts(read.candidates(), Random.Default).also { sessions.create(id, it, now, expiresAt) }
        } else {
            sessions.resume(id, now, expiresAt) ?: throw GroupNotFoundException()
        }
        val pageIds = ids.drop(offset).take(DISCOVER_PAGE_SIZE)
        val page = read.cards(pageIds).associateBy(DiscoverCard::id)
        val end = offset.toLong() + DISCOVER_PAGE_SIZE
        return DiscoverPage(
            id,
            pageIds.mapNotNull(page::get),
            end.toInt().takeIf { end < ids.size },
        )
    }

    private companion object {
        const val SESSION_MINUTES = 30L
    }
}

internal const val DISCOVER_PAGE_SIZE = 20
private const val POPULAR_SLOTS = 12
private const val RECENT_PLACE_COUNT = 3

internal fun pickDiscoverPosts(candidates: List<DiscoverCandidate>, random: Random): List<Long> {
    val recentFirst = compareByDescending(DiscoverCandidate::savedAt).thenByDescending(DiscoverCandidate::postId)
    val byPlace = candidates.groupBy(DiscoverCandidate::placeId)
        .mapValues { (_, values) -> ArrayDeque(values.sortedWith(recentFirst)) }.toMutableMap()
    val included = mutableSetOf<Long>()
    val recent = ArrayDeque<Long>()
    val result = mutableListOf<Long>()
    var slots = emptyList<Boolean>()

    while (byPlace.isNotEmpty()) {
        byPlace.values.forEach { posts ->
            while (posts.firstOrNull()?.postId in included) posts.removeFirst()
        }
        byPlace.entries.removeIf { it.value.isEmpty() }
        if (byPlace.isEmpty()) break
        val index = result.size % DISCOVER_PAGE_SIZE
        if (index == 0) slots = List(DISCOVER_PAGE_SIZE) { it < POPULAR_SLOTS }.shuffled(random)
        val pool = byPlace.keys.filterNot(recent::contains).ifEmpty { byPlace.keys.toList() }
        val placeId = if (slots[index]) {
            pickWeightedPlace(pool, byPlace, random)
        } else {
            pool.random(random)
        }
        val post = byPlace.getValue(placeId).removeFirst()
        included += post.postId
        result += post.postId
        recent.addLast(placeId)
        if (recent.size > RECENT_PLACE_COUNT) recent.removeFirst()
    }
    return result
}

private fun pickWeightedPlace(
    pool: List<Long>,
    byPlace: Map<Long, ArrayDeque<DiscoverCandidate>>,
    random: Random,
): Long {
    val weights = pool.map { sqrt(byPlace.getValue(it).first().popularity.coerceAtLeast(1).toDouble()) }
    var ticket = random.nextDouble(weights.sum())
    return pool.zip(weights).firstOrNull { (_, weight) ->
        ticket -= weight
        ticket < 0.0
    }?.first ?: pool.last()
}
