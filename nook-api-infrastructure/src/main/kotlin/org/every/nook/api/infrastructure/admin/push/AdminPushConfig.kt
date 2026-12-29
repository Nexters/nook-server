package org.every.nook.api.infrastructure.admin.push

import org.every.nook.api.application.admin.push.AdminPushPort
import org.every.nook.api.application.admin.push.DispatchAdminPush
import org.every.nook.api.application.admin.push.QueuePush
import org.every.nook.api.application.admin.push.ReviewPush
import org.every.nook.api.application.admin.push.SavePushTemplate
import org.every.nook.api.application.push.PushNotificationSender
import org.every.nook.api.application.recap.RecapPushPort
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class AdminPushConfig {
    @Bean
    fun savePushTemplate(store: AdminPushPort) = SavePushTemplate(store)

    @Bean
    fun reviewPush(recap: RecapPushPort, store: AdminPushPort) = ReviewPush(recap, store)

    @Bean
    fun queuePush(review: ReviewPush, store: AdminPushPort) = QueuePush(review, store)

    @Bean
    fun dispatchAdminPush(
        store: AdminPushPort,
        review: ReviewPush,
        recap: RecapPushPort,
        sender: PushNotificationSender,
    ) = DispatchAdminPush(store, review, recap, sender)
}
