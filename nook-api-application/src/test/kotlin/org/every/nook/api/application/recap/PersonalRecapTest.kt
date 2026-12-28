package org.every.nook.api.application.recap

import java.time.LocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PersonalRecapTest {
    @Test
    fun `empty summary keeps zero buckets and has no invented highlights`() {
        val result = summarize("회원", 0, emptyList())
        assertEquals(RecapTotals(0, 0, 0), result.totals)
        assertNull(result.firstSave)
        assertNull(result.busiestDay)
        assertEquals(List(HOURS) { 0 }, result.hours)
    }

    @Test
    fun `counts places at first occurrence and keeps newest posts in the top district`() {
        val first = SaveRow(
            1,
            "첫 게시물",
            "a",
            LocalDateTime.parse("2026-11-01T23:59"),
            1,
            SavedPlace("첫 장소", "서울 마포구", "사진"),
            listOf("COZY"),
        )
        val second = first.copy(postId = 2, image = "b", time = first.time.plusMinutes(1))
        val result = summarize("회원", 1, listOf(first, second, second.copy(placeId = 2)))
        assertEquals(RecapTotals(2, 2, 1), result.totals)
        assertEquals("11월 1일", result.firstSave?.savedOn)
        assertEquals(listOf("b", "a"), result.hoodPostImages)
        assertEquals(listOf("마포구", 2), result.hoods.single())
        assertEquals(listOf("COZY", 2), result.moods.single())
        assertEquals(1, result.hours.first())
        assertEquals(1, result.hours.last())
    }

    private companion object {
        const val HOURS = 24
    }
}
