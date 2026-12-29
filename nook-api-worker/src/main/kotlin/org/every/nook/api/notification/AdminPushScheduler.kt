package org.every.nook.api.notification

import org.every.nook.api.application.admin.push.DispatchAdminPush
import org.springframework.context.annotation.Profile
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
@Profile("dev", "live")
class AdminPushScheduler(private val dispatch: DispatchAdminPush) {
    @Scheduled(fixedDelayString = "PT5S")
    fun poll() = dispatch()
}
