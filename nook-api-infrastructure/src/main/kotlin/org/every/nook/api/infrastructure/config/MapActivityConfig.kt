package org.every.nook.api.infrastructure.config

import org.every.nook.api.application.analytics.GetMapActivityUseCase
import org.every.nook.api.application.analytics.MapActivityPort
import org.every.nook.api.application.analytics.RecordMapActivityUseCase
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.time.Clock

@Configuration
class MapActivityConfig {
    @Bean
    fun recordMapActivityUseCase(port: MapActivityPort, clock: Clock) = RecordMapActivityUseCase(port, clock)

    @Bean
    fun getMapActivityUseCase(port: MapActivityPort, clock: Clock) = GetMapActivityUseCase(port, clock)
}
