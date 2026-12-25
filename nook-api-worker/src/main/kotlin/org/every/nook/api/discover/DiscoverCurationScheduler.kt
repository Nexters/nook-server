package org.every.nook.api.discover

import net.javacrumbs.shedlock.spring.annotation.SchedulerLock
import org.every.nook.api.application.discover.RefreshDiscoverCurationsUseCase
import org.every.nook.api.application.discover.RefreshDiscoverPopularityUseCase
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

@Component
class DiscoverCurationScheduler(
    private val refresh: RefreshDiscoverCurationsUseCase,
    private val popularity: RefreshDiscoverPopularityUseCase,
) {
    @Scheduled(cron = "0 0,30 6-7 * * *", zone = "Asia/Seoul")
    @SchedulerLock(name = "discover.popularity.refresh", lockAtMostFor = "20m")
    fun refreshPopularity() {
        popularity()
    }

    @Scheduled(cron = "0 0 6 * * *", zone = "Asia/Seoul")
    @SchedulerLock(name = "discover.curations.refresh", lockAtMostFor = "20m")
    fun refreshDaily() {
        refresh()
    }
}
