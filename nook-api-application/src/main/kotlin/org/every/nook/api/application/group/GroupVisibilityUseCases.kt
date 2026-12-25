package org.every.nook.api.application.group

import org.every.nook.api.application.group.error.GroupNotFoundException

enum class GroupVisibility { PUBLIC, LINK_ONLY, PRIVATE }

interface GroupVisibilityPort {
    fun find(ownerId: Long, groupId: Long): GroupVisibility?
    fun change(ownerId: Long, groupId: Long, visibility: GroupVisibility): GroupVisibility?
}

class GetGroupVisibilityUseCase(private val port: GroupVisibilityPort) {
    operator fun invoke(ownerId: Long, groupId: Long): GroupVisibility =
        port.find(ownerId, groupId) ?: throw GroupNotFoundException()
}

class ChangeGroupVisibilityUseCase(private val port: GroupVisibilityPort) {
    operator fun invoke(ownerId: Long, groupId: Long, visibility: GroupVisibility): GroupVisibility =
        port.change(ownerId, groupId, visibility) ?: throw GroupNotFoundException()
}
