package org.every.nook.api.application.recap

import java.time.Instant
import java.time.ZoneId

object RecapPeriod {
    val zone: ZoneId = ZoneId.of("Asia/Seoul")
    val start: Instant = Instant.parse("2025-12-31T15:00:00Z")
    val end: Instant = Instant.parse("2026-12-27T15:00:00Z")
    const val YEAR = 2026
}

data class RecapPost(val title: String, val area: String, val imageUrl: String)

data class TopPlace(val name: String, val area: String, val imageUrl: String, val postCount: Int)

data class GlobalRecap(val nookTopPosts: List<RecapPost>, val nookTopPlace: TopPlace?)

interface GlobalRecapPort {
    fun load(): GlobalRecap?

    fun aggregate(): GlobalRecap

    fun store(value: GlobalRecap)
}

class BuildGlobalRecap(private val port: GlobalRecapPort) {
    operator fun invoke(now: Instant) {
        require(now >= RecapPeriod.end)
        if (port.load() == null) port.store(port.aggregate())
    }
}

class GetGlobalRecap(private val port: GlobalRecapPort) {
    operator fun invoke(): GlobalRecap = port.load() ?: GlobalRecap(emptyList(), null)
}
