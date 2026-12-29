package org.every.nook.api.application.admin.push

import org.every.nook.api.application.admin.AdminActor
import org.every.nook.api.application.recap.RecapPeriod
import org.every.nook.api.application.recap.RecapPushPort
import org.every.nook.api.application.recap.RecapTarget
import java.security.MessageDigest
import java.time.Clock
import java.time.Instant
import java.util.HexFormat

data class PushTemplate(val id: Long?, val draft: PushDraft)

data class PushReview(val members: Int, val devices: Int, val key: String, val time: Long)

data class PushRequest(val draft: PushDraft, val review: PushReview)

data class PushCampaign(
    val id: Long,
    val request: PushRequest,
    val actor: String,
    val status: String,
    val createdAt: Instant,
    val accepted: Int,
    val failed: Int,
)

interface AdminPushPort {
    fun templates(): List<PushTemplate>
    fun save(template: PushTemplate, actor: String)
    fun history(): List<PushCampaign>
    fun enqueue(request: PushRequest, actor: String)
    fun next(): PushCampaign?
    fun record(id: Long, status: String, accepted: Int, failed: Int)
    fun disableInvalid(tokens: List<String>)
    fun subscribers(nickname: String?): List<RecapTarget>
    fun testTargets(nickname: String): List<RecapTarget>
}

class SavePushTemplate(private val store: AdminPushPort) {
    operator fun invoke(template: PushTemplate, actor: AdminActor) {
        template.draft.validate()
        store.save(template.copy(draft = template.draft.copy(inputs = emptyMap(), testNickname = "")), actor.email)
    }
}

class ReviewPush(
    private val recap: RecapPushPort,
    private val store: AdminPushPort,
    private val clock: Clock = Clock.systemUTC(),
) {
    operator fun invoke(draft: PushDraft, actor: AdminActor): PushReview =
        prepare(draft, actor.email, clock.instant().epochSecond).first

    internal fun prepare(draft: PushDraft, actor: String, time: Long): Pair<PushReview, List<RecapTarget>> {
        draft.validate()
        val now = clock.instant()
        validatePush(now.epochSecond - time in 0..VALID_SECONDS, "검토 시간이 지났습니다. 다시 확인해 주세요.")
        val targets = targets(draft, now)
        val digest = MessageDigest.getInstance("SHA-256")
        fun add(value: String) {
            digest.update("${value.length}:$value".toByteArray())
        }
        listOf(actor, time.toString(), draft.name, draft.title, draft.body, draft.testNickname).forEach(::add)
        add(draft.audience.name)
        add(draft.destination.name)
        targets.sortedBy { it.token }.forEach {
            val message = draft.render(it)
            listOf(it.user.toString(), it.token, message.title, message.body).forEach(::add)
        }
        val key = HexFormat.of().formatHex(digest.digest())
        return PushReview(targets.distinctBy { it.user }.size, targets.size, key, time) to targets
    }

    private fun targets(draft: PushDraft, now: Instant): List<RecapTarget> {
        val nickname = draft.testNickname.takeIf(String::isNotBlank)
        return when {
            draft.audience == PushAudience.ALL -> store.subscribers(nickname)

            nickname != null -> store.testTargets(nickname)

            else -> {
                validatePush(now >= RecapPeriod.end && now < close, "리캡 발송 기간이 아닙니다.")
                recap.eligible()
            }
        }.filter { nickname == null || it.nickname == nickname }
    }

    internal fun verified(request: PushRequest, actor: String): List<RecapTarget> {
        val (current, targets) = prepare(request.draft, actor, request.review.time)
        validatePush(current == request.review && targets.isNotEmpty(), "대상 또는 문구가 변경되었습니다. 다시 검토해 주세요.")
        return targets
    }

    private companion object {
        const val VALID_SECONDS = 600L
        val close: Instant = Instant.parse("2027-01-31T15:00:00Z")
    }
}

class QueuePush(private val review: ReviewPush, private val store: AdminPushPort) {
    operator fun invoke(request: PushRequest, actor: AdminActor) {
        review.verified(request, actor.email)
        store.enqueue(request, actor.email)
    }
}
