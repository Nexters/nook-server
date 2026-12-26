package org.every.nook.api.application.admin

enum class PostPublicationRestriction { NONE, PUBLIC_RESTRICTED, RIGHTS_BLOCKED }

data class SetPostPublicationRestriction(
    val instagramPostId: String,
    val restriction: PostPublicationRestriction,
    val reason: String,
    val actor: AdminActor,
)

fun interface AdminPostPublicationPort {
    fun set(command: SetPostPublicationRestriction)
}

class SetPostPublicationRestrictionUseCase(private val port: AdminPostPublicationPort) {
    operator fun invoke(command: SetPostPublicationRestriction) {
        require(command.instagramPostId.matches(Regex("[A-Za-z0-9_-]{1,255}")))
        require(command.reason.isNotBlank() && command.reason.length <= MAX_REASON_LENGTH)
        port.set(command.copy(reason = command.reason.trim()))
    }

    private companion object {
        const val MAX_REASON_LENGTH = 500
    }
}
