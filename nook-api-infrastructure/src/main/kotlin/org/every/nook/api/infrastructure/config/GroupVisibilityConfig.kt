package org.every.nook.api.infrastructure.config

import org.every.nook.api.application.group.ChangeGroupVisibilityUseCase
import org.every.nook.api.application.group.GetGroupVisibilityUseCase
import org.every.nook.api.application.group.GetPublicDirectoryArchiveUseCase
import org.every.nook.api.application.group.GetPublicDirectoryPlaceUseCase
import org.every.nook.api.application.group.GetPublicDirectoryPostUseCase
import org.every.nook.api.application.group.GroupVisibilityPort
import org.every.nook.api.application.group.ListPublicDirectoryIdsUseCase
import org.every.nook.api.application.group.PublicArchiveDirectoryPort
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class GroupVisibilityConfig {
    @Bean
    fun getGroupVisibilityUseCase(port: GroupVisibilityPort) = GetGroupVisibilityUseCase(port)

    @Bean
    fun changeGroupVisibilityUseCase(port: GroupVisibilityPort) = ChangeGroupVisibilityUseCase(port)

    @Bean
    fun getPublicDirectoryArchiveUseCase(port: PublicArchiveDirectoryPort) = GetPublicDirectoryArchiveUseCase(port)

    @Bean
    fun getPublicDirectoryPostUseCase(port: PublicArchiveDirectoryPort) = GetPublicDirectoryPostUseCase(port)

    @Bean
    fun getPublicDirectoryPlaceUseCase(port: PublicArchiveDirectoryPort) = GetPublicDirectoryPlaceUseCase(port)

    @Bean
    fun listPublicDirectoryIdsUseCase(port: PublicArchiveDirectoryPort) = ListPublicDirectoryIdsUseCase(port)
}
