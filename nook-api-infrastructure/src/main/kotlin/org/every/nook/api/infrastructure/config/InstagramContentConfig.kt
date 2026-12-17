package org.every.nook.api.infrastructure.config

import org.every.nook.api.application.config.RuntimeConfigurationReader
import org.every.nook.api.application.content.PostContentExtractor
import org.every.nook.api.application.content.PostSourceResolver
import org.every.nook.api.application.content.PostUrlResolver
import org.every.nook.api.infrastructure.instagram.ApifyInstagramMapper
import org.every.nook.api.infrastructure.instagram.ApifyInstagramPostContentExtractor
import org.every.nook.api.infrastructure.instagram.ApifyProperties
import org.every.nook.api.infrastructure.instagram.BrightDataInstagramMapper
import org.every.nook.api.infrastructure.instagram.BrightDataInstagramPostContentExtractor
import org.every.nook.api.infrastructure.instagram.BrightDataProperties
import org.every.nook.api.infrastructure.instagram.InstagramPostContentExtractor
import org.every.nook.api.infrastructure.instagram.InstagramPostSourceResolver
import org.every.nook.api.infrastructure.instagram.InstagramShareUrlResolver
import org.every.nook.api.infrastructure.persistence.cache.ScrapingProviderResponseCache
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import tools.jackson.module.kotlin.jacksonObjectMapper
import java.net.http.HttpClient
import java.time.Duration

@Configuration
@EnableConfigurationProperties(BrightDataProperties::class, ApifyProperties::class)
class InstagramContentConfig {
    @Bean
    fun instagramPostSourceResolver(): PostSourceResolver = InstagramPostSourceResolver()

    @Bean
    fun instagramShareUrlResolver(): PostUrlResolver {
        val client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(SHARE_CONNECT_TIMEOUT_SECONDS))
            .build()
        val factory = JdkClientHttpRequestFactory(client).apply {
            setReadTimeout(Duration.ofSeconds(SHARE_READ_TIMEOUT_SECONDS))
        }
        return InstagramShareUrlResolver(RestClient.builder().requestFactory(factory).build())
    }

    @Bean
    fun brightDataInstagramMapper(): BrightDataInstagramMapper = BrightDataInstagramMapper()

    @Bean
    fun apifyInstagramMapper(): ApifyInstagramMapper = ApifyInstagramMapper()

    @Bean
    fun brightDataRestClient(properties: BrightDataProperties): RestClient {
        val requestFactory = SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(properties.connectTimeout)
            setReadTimeout(properties.readTimeout)
        }
        return RestClient.builder()
            .baseUrl(properties.baseUrl)
            .requestFactory(requestFactory)
            .build()
    }

    @Bean
    fun apifyRestClient(properties: ApifyProperties): RestClient {
        val requestFactory = SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(properties.connectTimeout)
            setReadTimeout(properties.readTimeout)
        }
        return RestClient.builder()
            .baseUrl(properties.baseUrl)
            .requestFactory(requestFactory)
            .build()
    }

    @Bean
    fun instagramPostContentExtractor(
        @Qualifier("brightDataRestClient")
        brightDataRestClient: RestClient,
        @Qualifier("apifyRestClient")
        apifyRestClient: RestClient,
        brightDataProperties: BrightDataProperties,
        apifyProperties: ApifyProperties,
        brightDataMapper: BrightDataInstagramMapper,
        apifyMapper: ApifyInstagramMapper,
        responseCache: ScrapingProviderResponseCache,
        configurationReader: RuntimeConfigurationReader,
    ): PostContentExtractor {
        val objectMapper = jacksonObjectMapper()
        return InstagramPostContentExtractor(
            brightDataExtractor = BrightDataInstagramPostContentExtractor(
                restClient = brightDataRestClient,
                objectMapper = objectMapper,
                properties = brightDataProperties,
                mapper = brightDataMapper,
                responseCache = responseCache,
            ),
            apifyExtractor = ApifyInstagramPostContentExtractor(
                restClient = apifyRestClient,
                objectMapper = objectMapper,
                properties = apifyProperties,
                mapper = apifyMapper,
                responseCache = responseCache,
            ),
            configurationReader = configurationReader,
        )
    }

    private companion object {
        const val SHARE_CONNECT_TIMEOUT_SECONDS = 2L
        const val SHARE_READ_TIMEOUT_SECONDS = 3L
    }
}
