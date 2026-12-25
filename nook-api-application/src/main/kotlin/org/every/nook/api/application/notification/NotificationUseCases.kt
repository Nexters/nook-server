package org.every.nook.api.application.notification

import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class PlaceConnectionNotification(
    val id: Long,
    val unlinkedPostCount: Long,
    val createdAt: Instant,
    val readAt: Instant?,
)

data class NotificationInbox(
    val items: List<PlaceConnectionNotification>,
    val nextBeforeId: Long?,
    val hasUnread: Boolean,
    val placeConnectionEnabled: Boolean,
)

interface NotificationPort {
    fun list(userId: Long, beforeId: Long?, limit: Int): List<PlaceConnectionNotification>
    fun hasUnread(userId: Long): Boolean
    fun markRead(userId: Long, notificationId: Long, now: Instant)
    fun isPlaceConnectionEnabled(userId: Long): Boolean
    fun setPlaceConnectionEnabled(userId: Long, enabled: Boolean)
    fun generateWeeklyPlaceConnectionNotifications(date: LocalDate): Int
}

class GetNotificationInboxUseCase(private val port: NotificationPort) {
    operator fun invoke(userId: Long, beforeId: Long?, size: Int): NotificationInbox {
        require(size in 1..MAX_PAGE_SIZE && (beforeId == null || beforeId > 0))
        val page = port.list(userId, beforeId, size + 1)
        val items = page.take(size)
        return NotificationInbox(
            items = items,
            nextBeforeId = items.lastOrNull()?.id?.takeIf { page.size > size },
            hasUnread = port.hasUnread(userId),
            placeConnectionEnabled = port.isPlaceConnectionEnabled(userId),
        )
    }

    companion object {
        const val MAX_PAGE_SIZE = 100
    }
}

class ReadNotificationUseCase(private val port: NotificationPort, private val clock: Clock) {
    operator fun invoke(userId: Long, notificationId: Long) {
        require(notificationId > 0)
        port.markRead(userId, notificationId, clock.instant())
    }
}

class SetPlaceConnectionNotificationUseCase(private val port: NotificationPort) {
    operator fun invoke(userId: Long, enabled: Boolean) = port.setPlaceConnectionEnabled(userId, enabled)
}

class GenerateWeeklyPlaceConnectionNotificationsUseCase(private val port: NotificationPort, private val clock: Clock) {
    operator fun invoke(): Int {
        val seoul = clock.instant().atZone(SEOUL)
        require(seoul.dayOfWeek == DayOfWeek.FRIDAY)
        return port.generateWeeklyPlaceConnectionNotifications(seoul.toLocalDate())
    }

    private companion object {
        val SEOUL: ZoneId = ZoneId.of("Asia/Seoul")
    }
}
