package org.every.nook.api.infrastructure.admin.push

import org.every.nook.api.application.admin.push.AdminPushPort
import org.every.nook.api.application.admin.push.InvalidPush
import org.every.nook.api.application.admin.push.PushCampaign
import org.every.nook.api.application.admin.push.PushDraft
import org.every.nook.api.application.admin.push.PushRequest
import org.every.nook.api.application.admin.push.PushTemplate
import org.every.nook.api.application.push.PushTokenPort
import org.every.nook.api.application.recap.RecapPeriod
import org.every.nook.api.application.recap.RecapTarget
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.ObjectMapper
import java.sql.ResultSet

@Component
class AdminPushAdapter(
    private val jdbc: JdbcTemplate,
    private val json: ObjectMapper,
    private val tokens: PushTokenPort,
) : AdminPushPort {
    override fun templates(): List<PushTemplate> = jdbc.query(
        "SELECT id,draft FROM admin_push_templates ORDER BY updated_at DESC,id DESC",
        { row, _ -> PushTemplate(row.getLong("id"), json.readValue(row.getString("draft"), PushDraft::class.java)) },
    )

    override fun save(template: PushTemplate, actor: String) {
        val draft = json.writeValueAsString(template.draft)
        if (template.id == null) {
            jdbc.update("INSERT INTO admin_push_templates(draft,actor) VALUES (?,?)", draft, actor)
        } else {
            val updated = jdbc.update(
                "UPDATE admin_push_templates SET draft=?, actor=?, updated_at=CURRENT_TIMESTAMP(6) WHERE id=?",
                draft,
                actor,
                template.id,
            )
            if (updated == 0) throw InvalidPush("템플릿을 찾을 수 없습니다.")
        }
    }

    override fun history(): List<PushCampaign> = jdbc.query(
        "SELECT * FROM admin_push_campaigns ORDER BY id DESC LIMIT 100",
        { row, _ -> campaign(row) },
    )

    private fun campaign(row: ResultSet) = PushCampaign(
        row.getLong("id"),
        json.readValue(row.getString("request_json"), PushRequest::class.java),
        row.getString("actor"),
        row.getString("status"),
        row.getTimestamp("created_at").toInstant(),
        row.getInt("accepted"),
        row.getInt("failed"),
    )

    override fun enqueue(request: PushRequest, actor: String) {
        try {
            jdbc.update(
                """
                INSERT INTO admin_push_campaigns(review_key,request_json,actor,status,members,devices)
                VALUES (?,?,?,'QUEUED',?,?)
                """.trimIndent(),
                request.review.key,
                json.writeValueAsString(request),
                actor,
                request.review.members,
                request.review.devices,
            )
        } catch (_: DuplicateKeyException) {
            throw InvalidPush("이미 접수한 발송입니다. 이력을 확인해 주세요.")
        }
    }

    override fun next(): PushCampaign? {
        val job = jdbc.query(
            "SELECT * FROM admin_push_campaigns WHERE status='QUEUED' ORDER BY id LIMIT 1",
            { row, _ -> campaign(row) },
        ).firstOrNull() ?: return null
        val claimed = jdbc.update(
            "UPDATE admin_push_campaigns SET status='RUNNING' WHERE id=? AND status='QUEUED'",
            job.id,
        )
        return job.takeIf { claimed == 1 }
    }

    override fun record(id: Long, status: String, accepted: Int, failed: Int) {
        jdbc.update(
            "UPDATE admin_push_campaigns SET status=?,accepted=?,failed=? WHERE id=?",
            status,
            accepted,
            failed,
            id,
        )
    }

    override fun disableInvalid(tokens: List<String>) {
        this.tokens.disable(tokens, "FCM token is invalid or unregistered")
    }

    override fun subscribers(nickname: String?): List<RecapTarget> = jdbc.query(
        """
        SELECT m.id,m.nickname,t.token
        FROM members m JOIN user_push_tokens t ON t.user_id=m.id AND t.enabled=1
        LEFT JOIN user_push_preferences p ON p.user_id=m.id
        WHERE m.status='ACTIVE' AND COALESCE(p.post_processing_enabled,1)=1
          AND (? IS NULL OR m.nickname=?)
        ORDER BY m.id
        """.trimIndent(),
        { row, _ -> RecapTarget(row.getLong("id"), row.getString("nickname"), row.getString("token")) },
        nickname,
        nickname,
    )

    override fun testTargets(nickname: String): List<RecapTarget> = jdbc.query(
        """
        SELECT m.id,m.nickname,t.token,r.payload->>'$.totals.places' AS places,
               r.payload->>'$.totals.posts' AS posts,r.payload->>'$.totals.archives' AS archives
        FROM members m JOIN user_push_tokens t ON t.user_id=m.id AND t.enabled=1
        JOIN annual_recaps r ON r.user_id=m.id AND r.recap_year=?
        LEFT JOIN user_push_preferences p ON p.user_id=m.id
        WHERE m.nickname=? AND m.status='ACTIVE' AND COALESCE(p.post_processing_enabled,1)=1
        """.trimIndent(),
        { row, _ ->
            RecapTarget(
                row.getLong("id"),
                row.getString("nickname"),
                row.getString("token"),
                row.getString("places"),
                row.getString("posts"),
                row.getString("archives"),
            )
        },
        RecapPeriod.YEAR,
        nickname,
    )
}
