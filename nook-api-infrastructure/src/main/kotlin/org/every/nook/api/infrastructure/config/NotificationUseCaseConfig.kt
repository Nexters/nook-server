package org.every.nook.api.infrastructure.config

import org.every.nook.api.application.notification.GenerateWeeklyPlaceConnectionNotificationsUseCase
import org.every.nook.api.application.notification.GetNotificationInboxUseCase
import org.every.nook.api.application.notification.NotificationPort
import org.every.nook.api.application.notification.ReadNotificationUseCase
import org.every.nook.api.application.notification.SetPlaceConnectionNotificationUseCase
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class NotificationUseCaseConfig {
    @Bean
    fun getNotificationInboxUseCase(port: NotificationPort) = GetNotificationInboxUseCase(port)

    @Bean
    fun readNotificationUseCase(port: NotificationPort, clock: Clock) = ReadNotificationUseCase(port, clock)

    @Bean
    fun setPlaceConnectionNotificationUseCase(port: NotificationPort) = SetPlaceConnectionNotificationUseCase(port)

    @Bean
    fun generateWeeklyPlaceConnectionNotificationsUseCase(port: NotificationPort, clock: Clock) =
        GenerateWeeklyPlaceConnectionNotificationsUseCase(port, clock)
}
