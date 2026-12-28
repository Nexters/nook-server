package org.every.nook.api.application.recap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class GlobalRecapTest {
    @Test
    fun `only builds once after midnight in Seoul`() {
        var snapshot: GlobalRecap? = null
        var calls = 0
        val port = object : GlobalRecapPort {
            override fun load() = snapshot

            override fun aggregate(): GlobalRecap {
                calls++
                return GlobalRecap(emptyList(), TopPlace("카페", "서울", "", 2))
            }

            override fun store(value: GlobalRecap) {
                snapshot = value
            }
        }
        val build = BuildGlobalRecap(port)
        assertFailsWith<IllegalArgumentException> { build(RecapPeriod.end.minusSeconds(1)) }
        build(RecapPeriod.end)
        build(RecapPeriod.end.plusSeconds(1))
        assertEquals(1, calls)
        assertEquals(2, GetGlobalRecap(port)().nookTopPlace?.postCount)
    }
}
