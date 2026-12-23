package org.every.nook.api.application.analytics

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

enum class MapActivityName { MAP_TAB_OPEN, PLACE_SHEET_OPEN, SHARE_SHEET_OPEN, EXTERNAL_MAP_OPEN }
enum class MapActivityPlatform { IOS, ANDROID, WEB }
enum class MapActivityShareTarget { POST, ARCHIVE }
enum class ExternalMapApp { NAVER, KAKAO, APPLE }

data class MapActivity(
    val eventId: UUID,
    val memberId: Long,
    val name: MapActivityName,
    val occurredAt: Instant,
    val platform: MapActivityPlatform,
    val entryScreen: String,
    val placeId: Long?,
    val shareTarget: MapActivityShareTarget?,
    val shareTargetId: Long?,
    val externalMapApp: ExternalMapApp?,
)

data class MapActivityCount(val name: MapActivityName, val dimension: String?, val users: Long, val events: Long)

interface MapActivityPort {
    fun store(event: MapActivity)
    fun count(from: Instant, until: Instant): List<MapActivityCount>
}

class RecordMapActivityUseCase(private val port: MapActivityPort, private val clock: Clock) {
    operator fun invoke(event: MapActivity) {
        val now = clock.instant()
        require(event.occurredAt <= now && event.occurredAt >= now.minus(Duration.ofDays(EVENT_MAX_AGE_DAYS)))
        require(ENTRY_SCREEN.matches(event.entryScreen))
        require((event.placeId != null) == (event.name in PLACE_EVENTS))
        require(event.placeId == null || event.placeId > 0)
        val isShare = event.name == MapActivityName.SHARE_SHEET_OPEN
        require((event.shareTarget != null) == isShare && (event.shareTargetId != null) == isShare)
        require(event.shareTargetId == null || event.shareTargetId > 0)
        require((event.externalMapApp != null) == (event.name == MapActivityName.EXTERNAL_MAP_OPEN))
        port.store(event)
    }

    private companion object {
        const val EVENT_MAX_AGE_DAYS = 30L
        val ENTRY_SCREEN = Regex("[a-z][a-z0-9_]{0,39}")
        val PLACE_EVENTS = setOf(MapActivityName.PLACE_SHEET_OPEN, MapActivityName.EXTERNAL_MAP_OPEN)
    }
}

class GetMapActivityUseCase(private val port: MapActivityPort, private val clock: Clock) {
    operator fun invoke(days: Int): List<MapActivityCount> {
        require(days in SUPPORTED_PERIODS)
        val today = LocalDate.now(clock.withZone(KST))
        val start = today.minusDays(days.toLong()).atStartOfDay(KST).toInstant()
        val end = today.atStartOfDay(KST).toInstant()
        val counts = port.count(start, end)
        val totals = counts.filter { it.dimension == null }.associateBy { it.name }
        return MapActivityName.entries.flatMap { name ->
            listOf(totals[name] ?: MapActivityCount(name, null, 0, 0)) +
                counts.filter { it.name == name && it.dimension != null }.sortedBy { it.dimension }
        }
    }

    private companion object {
        val SUPPORTED_PERIODS = setOf(7, 30)
        val KST = ZoneId.of("Asia/Seoul")
    }
}
