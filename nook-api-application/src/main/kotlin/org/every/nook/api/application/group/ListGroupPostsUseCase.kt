package org.every.nook.api.application.group

import org.every.nook.api.application.analytics.UserAnalyticsEventName
import org.every.nook.api.application.analytics.UserAnalyticsEventRecorder
import org.every.nook.api.application.analytics.UserAnalyticsRecord
import org.every.nook.api.application.analytics.UserAnalyticsTargetType
import org.every.nook.api.application.group.error.GroupNotFoundException
import org.every.nook.api.application.group.port.GroupPostQueryPort

class ListGroupPostsUseCase(
    private val groupPostQueryPort: GroupPostQueryPort,
    private val groupReadAccessPort: org.every.nook.api.application.group.port.GroupReadAccessPort =
        org.every.nook.api.application.group.port.GroupReadAccessPort { memberId, _ -> memberId },
    private val analyticsRecorder: UserAnalyticsEventRecorder = UserAnalyticsEventRecorder.NONE,
) {
    operator fun invoke(query: Query): GroupPostPage {
        val owner = groupReadAccessPort.resolveOwnerId(query.userId, query.groupId) ?: throw GroupNotFoundException()
        val result = (
            if (owner == query.userId) {
                groupPostQueryPort.findAll(owner, query.groupId, query.page, query.size)
            } else {
                groupPostQueryPort.findShared(owner, query.groupId, query.page, query.size)
            }
            ) ?: throw GroupNotFoundException()
        if (query.page == 0) {
            analyticsRecorder.record(
                UserAnalyticsRecord(
                    eventName = UserAnalyticsEventName.ARCHIVE_VIEW,
                    memberId = query.userId,
                    targetType = UserAnalyticsTargetType.GROUP,
                    targetId = query.groupId,
                ),
            )
        }
        return result
    }

    data class Query(val userId: Long, val groupId: Long, val page: Int, val size: Int)
}
