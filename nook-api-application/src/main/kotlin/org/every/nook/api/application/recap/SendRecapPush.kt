package org.every.nook.api.application.recap

import org.every.nook.api.application.push.PushMessage
import org.every.nook.api.application.push.PushNotificationSender
import java.time.Instant

data class RecapTarget(
    val user: Long,
    val nickname: String,
    val token: String,
    val places: String? = null,
    val posts: String? = null,
    val archives: String? = null,
)

interface RecapPushPort {
    fun eligible(): List<RecapTarget>

    fun claim(user: Long): Boolean

    fun complete(user: Long, status: String, invalid: List<String>)
}

class SendRecapPush(private val port: RecapPushPort, private val sender: PushNotificationSender) {
    operator fun invoke(now: Instant) {
        require(now >= RecapPeriod.end && now < CLOSE)
        val targets = port.eligible().groupBy { it.user }
        var failures = 0
        targets.forEach { (user, devices) ->
            if (port.claim(user)) {
                val result = sender.send(devices.map { it.token }.distinct(), message(devices.first().nickname))
                val status = when {
                    result.successCount == 0 -> "FAILED"
                    result.failureCount > 0 -> "PARTIAL"
                    else -> "SENT"
                }
                port.complete(user, status, result.invalidTokens)
                if (status != "SENT") failures++
            }
        }
        check(failures == 0) { "Recap notifications with delivery failures: $failures" }
    }

    private fun message(nickname: String) = PushMessage(
        title = "@${nickname}의 누크 연말결산이 도착했어요",
        body = "올해 저장한 장소를 돌아보세요.",
        data = mapOf("type" to "RECAP", "path" to "/recap", "year" to RecapPeriod.YEAR.toString()),
    )

    private companion object {
        val CLOSE: Instant = Instant.parse("2027-01-31T15:00:00Z")
    }
}
