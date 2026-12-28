package org.every.nook.api.application.recap

import org.every.nook.api.application.push.PushSendResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SendRecapPushTest {
    @Test
    fun `claims once before dispatch even when rerun with stale targets`() {
        var claimed = false
        var calls = 0
        val port = object : RecapPushPort {
            override fun eligible() = List(2) { RecapTarget(1, "회원", "device") }

            override fun claim(user: Long): Boolean = (!claimed).also { claimed = true }

            override fun complete(user: Long, status: String, invalid: List<String>) {
                assertEquals("SENT", status)
            }
        }
        val send = SendRecapPush(port) { tokens, message ->
            calls++
            assertEquals(listOf("device"), tokens)
            assertEquals("@회원의 누크 연말결산이 도착했어요", message.title)
            assertEquals("/recap", message.data["path"])
            PushSendResult(1, 0, emptyList())
        }
        assertFailsWith<IllegalArgumentException> { send(RecapPeriod.end.minusSeconds(1)) }
        send(RecapPeriod.end)
        send(RecapPeriod.end)
        assertEquals(1, calls)
    }
}
