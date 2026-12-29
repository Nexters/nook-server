package org.every.nook.api.application.admin.push

import org.every.nook.api.application.admin.AdminActor
import org.every.nook.api.application.push.PushMessage
import org.every.nook.api.application.push.PushSendResult
import org.every.nook.api.application.recap.RecapPeriod
import org.every.nook.api.application.recap.RecapPushPort
import org.every.nook.api.application.recap.RecapTarget
import java.time.Clock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DispatchAdminPushTest {
    private val store = FakePushStore()
    private val actor = AdminActor("subject", "admin@example.com")
    private val review = ReviewPush(store, store, Clock.fixed(RecapPeriod.end, RecapPeriod.zone))
    private val queue = QueuePush(review, store)
    private val sent = mutableListOf<PushMessage>()
    private val dispatch = DispatchAdminPush(store, review, store) { _, message ->
        sent.add(message)
        PushSendResult(1, 0, emptyList())
    }
    private val draft = PushDraft("결산", "{{nickname}}의 {{year}}년", "{{placeCount}}곳")

    @Test
    fun `dispatch personalizes and respects a prior batch claim`() {
        val request = PushRequest(draft, review(draft, actor))
        queue(request, actor)
        dispatch()
        queue(request, actor)
        dispatch()
        assertEquals("누크의 2026년", sent.single().title)
        assertEquals("5곳", sent.single().body)
        assertEquals("/recap", sent.single().data["path"])
        assertEquals("SENT", store.delivery)
        assertEquals("CHANGED", store.status)
    }

    private val notice = PushDraft(
        "점검",
        "{{nickname}}님께 알려드려요",
        "{{input:점검 시간}}에 시작합니다.",
        inputs = mapOf("input:점검 시간" to "오전 9시"),
        audience = PushAudience.ALL,
        destination = PushDestination.APP,
    )

    @Test
    fun generalNoticeDoesNotRequireOrConsumeRecap() {
        store.targets = emptyList()
        val request = PushRequest(notice, review(notice, actor))
        assertEquals(1, request.review.members)
        queue(request, actor)
        dispatch()
        assertEquals("회원님께 알려드려요", sent.single().title)
        assertEquals("오전 9시에 시작합니다.", sent.single().body)
        assertEquals(mapOf("type" to "NOTICE"), sent.single().data)
        assertTrue(store.claim(2))
        assertEquals(0, review(notice.copy(testNickname = "다른회원"), actor).devices)
    }

    @Test
    fun incompatibleFieldsAndChangedDestinationAreRejected() {
        assertFailsWith<InvalidPush> { review(notice.copy(inputs = emptyMap()), actor) }
        assertFailsWith<InvalidPush> { review(notice.copy(body = "{{placeCount}}"), actor) }
        assertFailsWith<InvalidPush> { review(notice.copy(destination = PushDestination.RECAP), actor) }
        val changed = draft.copy(destination = PushDestination.APP)
        assertFailsWith<InvalidPush> { queue(PushRequest(changed, review(draft, actor)), actor) }
    }

    @Test
    fun `test does not consume annual claim`() {
        val test = draft.copy(testNickname = "누크", inputs = mapOf("eventName" to "겨울"), body = "{{eventName}}")
        queue(PushRequest(test, review(test, actor)), actor)
        dispatch()
        assertEquals("겨울", sent.single().body)
        assertTrue(sent.single().title.startsWith("[테스트]"))
        assertTrue(store.claim(1))
        assertEquals("DONE", store.status)
    }

    @Test
    fun `reject invalid variables missing values changed copy and another actor`() {
        listOf("{{unknown}}", "{{endDate}}", "{{nickname}").forEach {
            assertFailsWith<InvalidPush> { review(draft.copy(body = it), actor) }
        }
        val request = PushRequest(draft, review(draft, actor))
        assertFailsWith<InvalidPush> { queue(request.copy(draft = draft.copy(body = "변경")), actor) }
        assertFailsWith<InvalidPush> { queue(request, actor.copy(email = "other@example.com")) }
        queue(request, actor)
        store.targets = emptyList()
        dispatch()
        assertTrue(sent.isEmpty())
        assertEquals("CHANGED", store.status)
    }
}

private class FakePushStore :
    AdminPushPort,
    RecapPushPort {
    var targets = listOf(RecapTarget(1, "누크", "device", "5"))
    var status = ""
    var delivery = ""
    private var claimed = false
    private var job: PushCampaign? = null

    override fun templates(): List<PushTemplate> = emptyList()
    override fun save(template: PushTemplate, actor: String) = Unit
    override fun history(): List<PushCampaign> = emptyList()
    override fun next() = job.also { job = null }
    override fun disableInvalid(tokens: List<String>) = Unit
    override fun subscribers(nickname: String?) = listOf(RecapTarget(2, "회원", "other"))
    override fun testTargets(nickname: String) = targets
    override fun eligible() = targets
    override fun claim(user: Long) = (!claimed).also { claimed = true }

    override fun enqueue(request: PushRequest, actor: String) {
        job = PushCampaign(1, request, actor, "QUEUED", RecapPeriod.end, 0, 0)
    }

    override fun record(id: Long, status: String, accepted: Int, failed: Int) {
        this.status = status
    }

    override fun complete(user: Long, status: String, invalid: List<String>) {
        delivery = status
    }
}
