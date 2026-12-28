package org.every.nook.api

import org.every.nook.api.application.recap.SendRecapPush
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component
import java.time.Instant

@Component
@ConditionalOnProperty(name = ["recap.job"], havingValue = "push")
class RecapPushRunner(private val send: SendRecapPush) : ApplicationRunner {
    override fun run(args: ApplicationArguments) = send(Instant.now())
}
