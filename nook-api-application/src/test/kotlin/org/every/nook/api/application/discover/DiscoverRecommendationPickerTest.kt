package org.every.nook.api.application.discover

import java.time.Instant
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class DiscoverRecommendationPickerTest {
    @Test
    fun `deduplicates original posts across places while retaining eligible posts`() {
        val now = Instant.parse("2026-12-25T00:00:00Z")
        val candidates = listOf(
            DiscoverCandidate(1, 31, 3, now),
            DiscoverCandidate(1, 32, 11, now),
            DiscoverCandidate(2, 31, 3, now.minusSeconds(30)),
            DiscoverCandidate(3, 32, 11, now.minusSeconds(60)),
        )

        val picked = pickDiscoverPosts(candidates, Random(10))
        assertEquals(setOf(1L, 2L, 3L), picked.toSet())
        assertEquals(3, picked.size)
    }

    @Test
    fun `spreads selection among four places when all have unselected posts`() {
        val candidates = (1L..4).flatMap { place ->
            (1L..5).map { post -> DiscoverCandidate(place * 10 + post, place, 2, Instant.EPOCH) }
        }

        val picked = pickDiscoverPosts(candidates, Random(20))

        assertEquals(20, picked.size)
        assertEquals(4, picked.take(4).map { it / 10 }.distinct().size)
    }
}
