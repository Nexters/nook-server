package org.every.nook.api.notification

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.every.nook.api.application.notification.GenerateWeeklyPlaceConnectionNotificationsUseCase
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class PlaceConnectionNotificationScheduler(private val generate: GenerateWeeklyPlaceConnectionNotificationsUseCase) {
    @Scheduled(cron = "0 0 12 * * FRI", zone = "Asia/Seoul")
    @SchedulerLock(name = "placeConnectionNotifications.generate", lockAtMostFor = "10m")
    fun generateWeekly() {
        generate()
    }
}
