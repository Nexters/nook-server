package org.every.nook.api

import org.every.nook.api.application.recap.BuildGlobalRecap
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import java.time.Instant

@Component
@ConditionalOnProperty(name = ["recap.job"], havingValue = "global")
class GlobalRecapRunner(private val build: BuildGlobalRecap) : ApplicationRunner {
    override fun run(args: ApplicationArguments) = build(Instant.now())
}
