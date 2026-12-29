package org.every.nook.api.application.admin.push

import org.every.nook.api.application.push.PushNotificationSender
import org.every.nook.api.application.recap.RecapPushPort
import org.every.nook.api.application.recap.RecapTarget

class DispatchAdminPush(
    private val store: AdminPushPort,
    private val review: ReviewPush,
    private val recap: RecapPushPort,
    private val sender: PushNotificationSender,
) {
    operator fun invoke() {
        val job = store.next() ?: return
        var accepted = 0
        var failed = 0
        var status = "FAILED"
        try {
            val draft = job.request.draft
            val targets = review.verified(job.request, job.actor)
            targets.groupBy { it.user }.forEach { (user, devices) ->
                val annual = draft.testNickname.isBlank() && draft.audience == PushAudience.RECAP
                if (!annual || recap.claim(user)) {
                    val result = send(draft, devices, annual)
                    accepted += result.successCount
                    failed += result.failureCount
                    store.record(job.id, "RUNNING", accepted, failed)
                }
            }
            val complete = accepted + failed == targets.size
            status = if (complete) "DONE" else "CHANGED"
        } catch (_: InvalidPush) {
            status = "CHANGED"
        } finally {
            store.record(job.id, status, accepted, failed)
        }
    }

    private fun send(draft: PushDraft, devices: List<RecapTarget>, annual: Boolean) = run {
        val message = draft.render(devices.first())
        val result = sender.send(
            devices.map { it.token }.distinct(),
            if (draft.testNickname.isNotBlank()) message.copy(title = "[테스트] ${message.title}") else message,
        )
        if (annual) {
            val status = when {
                result.successCount == 0 -> "FAILED"
                result.failureCount > 0 -> "PARTIAL"
                else -> "SENT"
            }
            recap.complete(devices.first().user, status, result.invalidTokens)
        } else if (result.invalidTokens.isNotEmpty()) {
            store.disableInvalid(result.invalidTokens)
        }
        result
    }
}
