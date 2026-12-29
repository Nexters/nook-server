package org.every.nook.api.application.admin.push

import org.every.nook.api.application.push.PushMessage
import org.every.nook.api.application.recap.RecapPeriod
import org.every.nook.api.application.recap.RecapTarget

class InvalidPush(val reason: String) : IllegalArgumentException(reason)

internal fun validatePush(valid: Boolean, reason: String) {
    if (!valid) throw InvalidPush(reason)
}

enum class PushAudience { ALL, RECAP }

enum class PushDestination { APP, RECAP }

data class PushDraft(
    val name: String,
    val title: String,
    val body: String,
    val active: Boolean = true,
    val inputs: Map<String, String> = emptyMap(),
    val testNickname: String = "",
    val audience: PushAudience = PushAudience.RECAP,
    val destination: PushDestination = PushDestination.RECAP,
) {
    fun validate() {
        validatePush(name.isNotBlank() && name.length <= NAME_LIMIT, "이름은 1~80자로 입력해 주세요.")
        validatePush(title.isNotBlank() && body.isNotBlank(), "제목과 본문을 입력해 주세요.")
        validatePush(title.length <= TITLE_LIMIT && body.length <= BODY_LIMIT, LENGTH_ERROR)
        validatePush(audience == PushAudience.RECAP || destination == PushDestination.APP, "결산은 결산 대상만 열 수 있습니다.")
        listOf(title, body).forEach {
            validatePush(audience == PushAudience.RECAP || !recapKeys.containsMatchIn(it), "결산 정보는 결산 대상만 쓸 수 있습니다.")
            val rest = variable.replace(it, "")
            validatePush('{' !in rest && '}' !in rest, "변수의 이름과 중괄호를 확인해 주세요.")
        }
        validatePush(inputs.keys.all { it in inputKeys || custom.matches(it) }, "지원하지 않는 입력값입니다.")
    }

    fun render(target: RecapTarget): PushMessage {
        val values = inputs + mapOf(
            "nickname" to target.nickname,
            "year" to RecapPeriod.YEAR.toString(),
            "placeCount" to target.places,
            "postCount" to target.posts,
            "archiveCount" to target.archives,
        )
        fun fill(text: String) = variable.replace(text) {
            values[it.groupValues[1]]?.takeIf(String::isNotBlank) ?: throw InvalidPush("누락된 값 ${it.value}")
        }
        val heading = fill(title)
        val content = fill(body)
        validatePush(heading.length <= TITLE_LIMIT && content.length <= BODY_LIMIT, LENGTH_ERROR)
        return PushMessage(
            heading,
            content,
            when (destination) {
                PushDestination.APP -> mapOf("type" to "NOTICE")

                PushDestination.RECAP -> mapOf(
                    "type" to "RECAP",
                    "path" to "/recap",
                    "year" to RecapPeriod.YEAR.toString(),
                )
            },
        )
    }

    private companion object {
        const val NAME_LIMIT = 80
        const val TITLE_LIMIT = 80
        const val BODY_LIMIT = 300
        const val LENGTH_ERROR = "변수 적용 후 제목 80자, 본문 300자까지 가능합니다."
        val inputKeys = setOf("eventName", "endDate")
        val custom = Regex("""input:[가-힣A-Za-z0-9][가-힣A-Za-z0-9 _-]{0,23}""")
        val recapKeys = Regex("""\{\{(year|placeCount|postCount|archiveCount)}}""")
        val variable = Regex(
            """\{\{(nickname|year|placeCount|postCount|archiveCount|eventName|endDate|${custom.pattern})}}""",
        )
    }
}
