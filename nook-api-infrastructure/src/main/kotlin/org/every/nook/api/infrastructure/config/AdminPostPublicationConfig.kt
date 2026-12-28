package org.every.nook.api.infrastructure.config

import org.every.nook.api.application.admin.AdminPostPublicationPort
import org.every.nook.api.application.admin.SetPostPublicationRestrictionUseCase
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class AdminPostPublicationConfig {
    @Bean
    fun setPostPublicationRestriction(port: AdminPostPublicationPort) = SetPostPublicationRestrictionUseCase(port)
}
