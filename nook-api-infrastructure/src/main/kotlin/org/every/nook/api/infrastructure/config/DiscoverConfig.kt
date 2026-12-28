package org.every.nook.api.infrastructure.config

import org.every.nook.api.application.discover.DiscoverCurationPort
import org.every.nook.api.application.discover.DiscoverPopularityPort
import org.every.nook.api.application.discover.DiscoverReadPort
import org.every.nook.api.application.discover.DiscoverSessionPort
import org.every.nook.api.application.discover.GetDiscoverCurationPostUseCase
import org.every.nook.api.application.discover.GetDiscoverCurationUseCase
import org.every.nook.api.application.discover.GetDiscoverPostUseCase
import org.every.nook.api.application.discover.GetDiscoverRecommendationsUseCase
import org.every.nook.api.application.discover.ListDiscoverCurationsUseCase
import org.every.nook.api.application.discover.RefreshDiscoverCurationsUseCase
import org.every.nook.api.application.discover.RefreshDiscoverPopularityUseCase
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class DiscoverConfig {
    @Bean
    fun getDiscoverRecommendationsUseCase(read: DiscoverReadPort, sessions: DiscoverSessionPort, clock: Clock) =
        GetDiscoverRecommendationsUseCase(read, sessions, clock)

    @Bean
    fun getDiscoverPostUseCase(read: DiscoverReadPort) = GetDiscoverPostUseCase(read)

    @Bean
    fun listDiscoverCurationsUseCase(curations: DiscoverCurationPort) = ListDiscoverCurationsUseCase(curations)

    @Bean
    fun getDiscoverCurationUseCase(curations: DiscoverCurationPort, read: DiscoverReadPort) =
        GetDiscoverCurationUseCase(curations, read)

    @Bean
    fun getDiscoverCurationPostUseCase(curations: DiscoverCurationPort, read: DiscoverReadPort) =
        GetDiscoverCurationPostUseCase(curations, read)

    @Bean
    fun refreshDiscoverPopularityUseCase(port: DiscoverPopularityPort, clock: Clock) =
        RefreshDiscoverPopularityUseCase(port, clock)

    @Bean
    fun refreshDiscoverCurationsUseCase(curations: DiscoverCurationPort, clock: Clock) =
        RefreshDiscoverCurationsUseCase(curations, clock)
}
