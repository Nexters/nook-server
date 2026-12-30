package org.every.nook.api.presentation.place

import org.every.nook.api.application.place.GetMapPlacesUseCase
import org.every.nook.api.application.place.GetPlaceDetailUseCase
import org.every.nook.api.application.place.GetRecentPlacesUseCase
import org.every.nook.api.application.place.MapPlaceView
import org.every.nook.api.application.place.PlaceAccessType
import org.every.nook.api.application.place.PlaceCandidate
import org.every.nook.api.application.place.PlaceDetailView
import org.every.nook.api.application.place.PlaceOrdering
import org.every.nook.api.application.place.PlacePostGroupView
import org.every.nook.api.application.place.PlacePostMediaTypeView
import org.every.nook.api.application.place.PlacePostMediaView
import org.every.nook.api.application.place.PlacePostPageView
import org.every.nook.api.application.place.PlacePostView
import org.every.nook.api.application.place.PlaceSearchResultView
import org.every.nook.api.application.place.PlaceSearchSliceView
import org.every.nook.api.application.place.PlaceSort
import org.every.nook.api.application.place.PlaceThumbnailParsingStatusView
import org.every.nook.api.application.place.RecentPlaceCursor
import org.every.nook.api.application.place.RecentPlaceSliceView
import org.every.nook.api.application.place.RecentPlaceView
import org.every.nook.api.application.place.SavedPlaceSearchGroupView
import org.every.nook.api.application.place.SavedPlaceSearchItemView
import org.every.nook.api.application.place.SavedPlaceSearchPageView
import org.every.nook.api.application.place.SearchPlacesUseCase
import org.every.nook.api.application.place.SearchSavedPlacesUseCase
import org.every.nook.api.application.place.UpdatePlaceBookmarkUseCase
import org.every.nook.api.application.place.UpdatePlaceMemoUseCase
import org.every.nook.api.presentation.auth.UserContextArgumentResolver
import org.every.nook.api.presentation.error.GlobalExceptionHandler
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.http.MediaType
import org.springframework.security.authentication.TestingAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import java.math.BigDecimal
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test

class PlaceControllerTest {
    private lateinit var mockMvc: MockMvc
    private lateinit var updatePlaceBookmarkUseCase: UpdatePlaceBookmarkUseCase
    private lateinit var updatePlaceMemoUseCase: UpdatePlaceMemoUseCase
    private lateinit var getPlaceDetailUseCase: GetPlaceDetailUseCase
    private lateinit var getMapPlacesUseCase: GetMapPlacesUseCase
    private lateinit var getRecentPlacesUseCase: GetRecentPlacesUseCase
    private lateinit var searchPlacesUseCase: SearchPlacesUseCase
    private lateinit var searchSavedPlacesUseCase: SearchSavedPlacesUseCase

    @BeforeTest
    fun setUp() {
        SecurityContextHolder.getContext().authentication =
            TestingAuthenticationToken(TEST_USER_ID.toString(), "credentials", "ROLE_USER")
        updatePlaceBookmarkUseCase = mock(UpdatePlaceBookmarkUseCase::class.java)
        getPlaceDetailUseCase = mock(GetPlaceDetailUseCase::class.java)
        getMapPlacesUseCase = mock(GetMapPlacesUseCase::class.java)
        getRecentPlacesUseCase = mock(GetRecentPlacesUseCase::class.java)
        searchPlacesUseCase = mock(SearchPlacesUseCase::class.java)
        searchSavedPlacesUseCase = mock(SearchSavedPlacesUseCase::class.java)
        updatePlaceMemoUseCase = mock(UpdatePlaceMemoUseCase::class.java)
        mockMvc = MockMvcBuilders
            .standaloneSetup(
                PlaceController(
                    updatePlaceBookmarkUseCase,
                    updatePlaceMemoUseCase,
                    getPlaceDetailUseCase,
                    getMapPlacesUseCase,
                    getRecentPlacesUseCase,
                    searchPlacesUseCase,
                    searchSavedPlacesUseCase,
                ),
            )
            .setCustomArgumentResolvers(UserContextArgumentResolver())
            .setControllerAdvice(GlobalExceptionHandler())
            .build()
    }

    @AfterTest
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `returns place detail and only the current user's related posts`() {
        val query = GetPlaceDetailUseCase.Query(userId = TEST_USER_ID, placeId = 17, page = 1, size = 10)
        `when`(getPlaceDetailUseCase(query)).thenReturn(
            PlaceDetailView(
                id = 17,
                provider = "KAKAO",
                externalPlaceId = "1234",
                name = "원동미나리삼겹살",
                address = "서울 용산구 한강대로77길 4-1",
                latitude = BigDecimal("37.1"),
                longitude = BigDecimal("127.1"),
                category = "음식점 > 한식",
                phoneNumber = "02-123-4567",
                thumbnailUrl = "https://example.com/place-thumbnail.jpg",
                thumbnailParsingStatus = PlaceThumbnailParsingStatusView.COMPLETED,
                bookmarked = true,
                memo = "주말 방문",
                posts = PlacePostPageView(
                    items = listOf(
                        PlacePostView(
                            postId = 21,
                            title = "용산 미나리삼겹살",
                            authorIdentifier = "author",
                            representativeMedia = PlacePostMediaView(
                                PlacePostMediaTypeView.IMAGE,
                                "https://example.com/image.jpg",
                            ),
                            savedAt = Instant.parse("2026-07-27T00:00:00Z"),
                            groups = listOf(PlacePostGroupView(17, "맛집", "YELLOW")),
                        ),
                    ),
                    page = 1,
                    size = 10,
                    totalElements = 11,
                    totalPages = 2,
                    hasNext = false,
                ),
            ),
        )

        mockMvc.get("/api/v1/places/17?page=1&size=10")
            .andExpect {
                status { isOk() }
                jsonPath("$.success.id") { value(17) }
                jsonPath("$.success.displayCategory") { value("한식") }
                jsonPath("$.success.bookmarked") { value(true) }
                jsonPath("$.success.thumbnailUrl") { value("https://example.com/place-thumbnail.jpg") }
                jsonPath("$.success.posts.items[0].postId") { value(21) }
                jsonPath("$.success.posts.items[0].representativeMedia.type") { value("IMAGE") }
                jsonPath("$.success.posts.items[0].groups[0].id") { value(17) }
                jsonPath("$.success.posts.items[0].groups[0].name") { value("맛집") }
                jsonPath("$.success.posts.items[0].groups[0].color") { value("YELLOW") }
                jsonPath("$.success.posts.items[0].savedAt") { value("2026-07-27T09:00:00+09:00") }
                jsonPath("$.success.posts.totalElements") { value(11) }
            }

        verify(getPlaceDetailUseCase)(query)
    }

    @Test
    fun `returns lightweight map places inside requested bounds`() {
        val query = GetMapPlacesUseCase.Query(
            userId = TEST_USER_ID,
            northLatitude = BigDecimal("37.6"),
            westLongitude = BigDecimal("126.8"),
            southLatitude = BigDecimal("37.4"),
            eastLongitude = BigDecimal("127.2"),
        )
        `when`(getMapPlacesUseCase(query)).thenReturn(
            listOf(
                MapPlaceView(
                    id = 17,
                    name = "퍼머넌트해비탯",
                    city = "서울",
                    category = "음식점",
                    latitude = BigDecimal("37.5"),
                    longitude = BigDecimal("127.0"),
                    color = "BLUE",
                    thumbnailUrl = "https://example.com/map-place.jpg",
                    thumbnailParsingStatus = PlaceThumbnailParsingStatusView.COMPLETED,
                ),
            ),
        )

        mockMvc.get(
            "/api/v1/places/map" +
                "?northLatitude=37.6&westLongitude=126.8&southLatitude=37.4&eastLongitude=127.2",
        ).andExpect {
            status { isOk() }
            jsonPath("$.success[0].id") { value(17) }
            jsonPath("$.success[0].name") { value("퍼머넌트해비탯") }
            jsonPath("$.success[0].city") { value("서울") }
            jsonPath("$.success[0].category") { value("음식점") }
            jsonPath("$.success[0].latitude") { value(37.5) }
            jsonPath("$.success[0].longitude") { value(127.0) }
            jsonPath("$.success[0].accessType") { value("OWNED") }
            jsonPath("$.success[0].shareToken") { value(null) }
            jsonPath("$.success[0].color") { value("BLUE") }
            jsonPath("$.success[0].thumbnailUrl") { value("https://example.com/map-place.jpg") }
            jsonPath("$.success[0].thumbnailParsingStatus") { value("COMPLETED") }
        }

        verify(getMapPlacesUseCase)(query)
    }

    @Test
    fun `map and search expose shared access metadata for public place detail navigation`() {
        val mapQuery = GetMapPlacesUseCase.Query(
            TEST_USER_ID,
            BigDecimal("37.6"),
            BigDecimal("126.8"),
            BigDecimal("37.4"),
            BigDecimal("127.2"),
        )
        val shared = MapPlaceView(
            id = 17,
            name = "공유 카페",
            city = "서울",
            category = "카페",
            latitude = BigDecimal("37.5"),
            longitude = BigDecimal("127.0"),
            color = "BLUE",
            thumbnailUrl = null,
            accessType = PlaceAccessType.SHARED,
            shareToken = "share-token-value",
        )
        `when`(getMapPlacesUseCase(mapQuery)).thenReturn(listOf(shared))
        val searchQuery = SearchSavedPlacesUseCase.Query(TEST_USER_ID, "카페", 0, 20)
        `when`(searchSavedPlacesUseCase(searchQuery)).thenReturn(
            SavedPlaceSearchPageView(
                items = listOf(
                    savedSearchItem(
                        name = "공유 카페",
                        address = "서울",
                        thumbnailUrl = null,
                        accessType = PlaceAccessType.SHARED,
                        shareToken = "share-token-value",
                    ),
                ),
                groups = emptyList(),
                page = 0,
                size = 20,
                totalElements = 1,
                totalPages = 1,
                hasNext = false,
            ),
        )

        mockMvc.get(
            "/api/v1/places/map?northLatitude=37.6&westLongitude=126.8&southLatitude=37.4&eastLongitude=127.2",
        ).andExpect {
            status { isOk() }
            jsonPath("$.success[0].accessType") { value("SHARED") }
            jsonPath("$.success[0].shareToken") { value("share-token-value") }
        }
        mockMvc.get("/api/v1/places/saved/search?query=카페").andExpect {
            status { isOk() }
            jsonPath("$.success.items[0].accessType") { value("SHARED") }
            jsonPath("$.success.items[0].latitude") { value(37.541234) }
            jsonPath("$.success.items[0].longitude") { value(127.055678) }
            jsonPath("$.success.items[0].shareToken") { value("share-token-value") }
        }
    }

    @Test
    fun `returns recent places with an opaque next cursor`() {
        val bookmarkedAt = Instant.parse("2026-07-27T00:00:00Z")
        `when`(
            getRecentPlacesUseCase(
                GetRecentPlacesUseCase.Query(
                    userId = TEST_USER_ID,
                    cursor = null,
                    size = 2,
                ),
            ),
        ).thenReturn(
            RecentPlaceSliceView(
                items = listOf(
                    RecentPlaceView(
                        bookmarkId = 31,
                        bookmarkedAt = bookmarkedAt,
                        id = 17,
                        name = "퍼머넌트해비탯",
                        city = "용인",
                        address = "경기 용인시",
                        category = "카페",
                        latitude = BigDecimal("37.5"),
                        longitude = BigDecimal("127.0"),
                        thumbnailUrl = "https://example.com/place.jpg",
                        thumbnailParsingStatus = PlaceThumbnailParsingStatusView.PROCESSING,
                    ),
                ),
                nextCursor = RecentPlaceCursor(bookmarkedAt, 31),
                hasNext = true,
                totalCount = 42,
            ),
        )

        mockMvc.get("/api/v1/places/recent?size=2")
            .andExpect {
                status { isOk() }
                jsonPath("$.success.items[0].id") { value(17) }
                jsonPath("$.success.items[0].name") { value("퍼머넌트해비탯") }
                jsonPath("$.success.items[0].city") { value("용인") }
                jsonPath("$.success.items[0].thumbnailUrl") { value("https://example.com/place.jpg") }
                jsonPath("$.success.items[0].thumbnailParsingStatus") { value("PROCESSING") }
                jsonPath("$.success.items[0].accessType") { value("OWNED") }
                jsonPath("$.success.items[0].shareToken") { value(null) }
                jsonPath("$.success.nextCursor") { isNotEmpty() }
                jsonPath("$.success.hasNext") { value(true) }
                jsonPath("$.success.totalCount") { value(42) }
            }
    }

    @Test
    fun `binds GPS ordering for recent and searched places`() {
        val ordering = PlaceOrdering(PlaceSort.NEAREST, BigDecimal("37.5"), BigDecimal("127"))
        val recent = GetRecentPlacesUseCase.Query(TEST_USER_ID, null, 20, ordering = ordering)
        val search = SearchSavedPlacesUseCase.Query(TEST_USER_ID, "카페", 0, 20, ordering = ordering)
        `when`(getRecentPlacesUseCase(recent)).thenReturn(RecentPlaceSliceView(emptyList(), null, false, 0))
        `when`(searchSavedPlacesUseCase(search)).thenReturn(
            SavedPlaceSearchPageView(emptyList(), emptyList(), 0, 20, 0, 0, false),
        )
        val parameters = "sort=NEAREST&latitude=37.5&longitude=127"
        mockMvc.get("/api/v1/places/recent?$parameters").andExpect { status { isOk() } }
        mockMvc.get("/api/v1/places/saved/search?query=카페&$parameters").andExpect { status { isOk() } }
        verify(getRecentPlacesUseCase).invoke(recent)
        verify(searchSavedPlacesUseCase).invoke(search)
    }

    @Test
    fun `rejects unknown sorting before querying`() {
        mockMvc.get("/api/v1/places/recent?sort=UNKNOWN").andExpect { status { isBadRequest() } }
        mockMvc.get("/api/v1/places/saved/search?query=카페&sort=UNKNOWN").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `exposes the share token of a recent place that is only reachable through a shared group`() {
        `when`(
            getRecentPlacesUseCase(
                GetRecentPlacesUseCase.Query(userId = TEST_USER_ID, cursor = null, size = 20),
            ),
        ).thenReturn(
            RecentPlaceSliceView(
                items = listOf(
                    recentPlaceView(accessType = PlaceAccessType.SHARED, shareToken = "share-token-value"),
                    recentPlaceView(accessType = PlaceAccessType.OWNED, shareToken = null),
                ),
                nextCursor = null,
                hasNext = false,
                totalCount = 2,
            ),
        )

        mockMvc.get("/api/v1/places/recent")
            .andExpect {
                status { isOk() }
                jsonPath("$.success.items[0].accessType") { value("SHARED") }
                jsonPath("$.success.items[0].shareToken") { value("share-token-value") }
                jsonPath("$.success.items[1].accessType") { value("OWNED") }
                jsonPath("$.success.items[1].shareToken") { value(null) }
            }
    }

    @Test
    fun `recent archive selection distinguishes omitted empty and multiple ids`() {
        listOf(null, emptyList(), listOf(1L, 2L)).forEach { groupIds ->
            val query = GetRecentPlacesUseCase.Query(TEST_USER_ID, null, 20, groupIds)
            `when`(getRecentPlacesUseCase(query)).thenReturn(
                RecentPlaceSliceView(emptyList(), null, false, totalCount = 0),
            )
            val suffix = groupIds?.joinToString(",")?.let { "?groupIds=$it" }.orEmpty()

            mockMvc.get("/api/v1/places/recent$suffix").andExpect {
                status { isOk() }
                jsonPath("$.success.items") { isEmpty() }
                jsonPath("$.success.hasNext") { value(false) }
                jsonPath("$.success.totalCount") { value(0) }
            }
            verify(getRecentPlacesUseCase)(query)
        }
    }

    @Test
    fun `map archive selection distinguishes omitted empty and multiple ids`() {
        listOf(null, emptyList(), listOf(1L, 2L)).forEach { groupIds ->
            val query = GetMapPlacesUseCase.Query(
                TEST_USER_ID,
                BigDecimal("37.6"),
                BigDecimal("126.8"),
                BigDecimal("37.4"),
                BigDecimal("127.2"),
                groupIds,
            )
            `when`(getMapPlacesUseCase(query)).thenReturn(emptyList())
            val suffix = groupIds?.joinToString(",")?.let { "&groupIds=$it" }.orEmpty()

            mockMvc.get(
                "/api/v1/places/map?northLatitude=37.6&westLongitude=126.8" +
                    "&southLatitude=37.4&eastLongitude=127.2$suffix",
            ).andExpect {
                status { isOk() }
                jsonPath("$.success") { isEmpty() }
            }
            verify(getMapPlacesUseCase)(query)
        }
    }

    @Test
    fun `rejects malformed and nonpositive archive ids`() {
        listOf("abc", "0", "-1", "1,-2", "1,,2", "1,").forEach { ids ->
            mockMvc.get("/api/v1/places/recent?groupIds=$ids").andExpect {
                status { isBadRequest() }
                jsonPath("$.error.errorCode") { value("INVALID_REQUEST") }
            }
            mockMvc.get(
                "/api/v1/places/map?northLatitude=37.6&westLongitude=126.8" +
                    "&southLatitude=37.4&eastLongitude=127.2&groupIds=$ids",
            ).andExpect { status { isBadRequest() } }
        }
    }

    @Test
    fun `normalizes only Seoul city names in recent places`() {
        val query = GetRecentPlacesUseCase.Query(userId = TEST_USER_ID, cursor = null, size = 20)
        val place = recentPlaceView(accessType = PlaceAccessType.OWNED, shareToken = null)
        val cities = listOf("서울특별시", "서울", "용인", null)
        `when`(getRecentPlacesUseCase(query)).thenReturn(
            RecentPlaceSliceView(
                items = cities.map { place.copy(city = it, address = "서울특별시 성동구") },
                nextCursor = null,
                hasNext = false,
                totalCount = cities.size.toLong(),
            ),
        )

        mockMvc.get("/api/v1/places/recent").andExpect {
            status { isOk() }
            jsonPath("$.success.items[0].city") { value("서울") }
            jsonPath("$.success.items[0].address") { value("서울특별시 성동구") }
            jsonPath("$.success.items[1].city") { value("서울") }
            jsonPath("$.success.items[2].city") { value("용인") }
            jsonPath("$.success.items[3].city") { value(null) }
        }
    }

    private fun recentPlaceView(accessType: PlaceAccessType, shareToken: String?) = RecentPlaceView(
        bookmarkId = 31,
        bookmarkedAt = Instant.parse("2026-07-27T00:00:00Z"),
        id = 17,
        name = "퍼머넌트해비탯",
        city = "용인",
        address = "경기 용인시",
        category = "카페",
        latitude = BigDecimal("37.5"),
        longitude = BigDecimal("127.0"),
        thumbnailUrl = "https://example.com/place.jpg",
        accessType = accessType,
        shareToken = shareToken,
    )

    @Test
    fun `returns paged place candidates for manual connection`() {
        val query = SearchPlacesUseCase.Query(
            userId = TEST_USER_ID,
            keyword = "퍼머넌트해비탯",
            page = 1,
            size = 10,
            longitude = BigDecimal("127.0"),
            latitude = BigDecimal("37.5"),
        )
        `when`(searchPlacesUseCase(query)).thenReturn(
            PlaceSearchSliceView(
                items = listOf(
                    PlaceSearchResultView(
                        selectionToken = "signed-token",
                        existingPlaceId = 17,
                        candidate = PlaceCandidate(
                            provider = "KAKAO",
                            externalPlaceId = "1234",
                            name = "퍼머넌트해비탯",
                            address = "경기 용인시",
                            latitude = BigDecimal("37.5"),
                            longitude = BigDecimal("127.0"),
                            category = "음식점",
                            providerCategory = "음식점 > 카페 > 베이커리",
                            phoneNumber = null,
                            providerUrl = null,
                            distanceMeters = 1200,
                        ),
                    ),
                ),
                page = 1,
                size = 10,
                hasNext = true,
            ),
        )

        mockMvc.get(
            "/api/v1/places/search" +
                "?query=퍼머넌트해비탯&page=1&size=10&longitude=127.0&latitude=37.5",
        ).andExpect {
            status { isOk() }
            jsonPath("$.success.items[0].selectionToken") { value("signed-token") }
            jsonPath("$.success.items[0].existingPlaceId") { value(17) }
            jsonPath("$.success.items[0].name") { value("퍼머넌트해비탯") }
            jsonPath("$.success.items[0].category") { value("음식점") }
            jsonPath("$.success.items[0].categoryGroup") { value("CAFE") }
            jsonPath("$.success.items[0].displayCategory") { value("베이커리") }
            jsonPath("$.success.items[0].distanceMeters") { value(1200) }
            jsonPath("$.success.hasNext") { value(true) }
        }

        verify(searchPlacesUseCase)(query)
    }

    @Test
    fun `returns the first six current user posts connected to an existing place`() {
        val query = GetPlaceDetailUseCase.Query(
            userId = TEST_USER_ID,
            placeId = 17,
            page = 0,
            size = 6,
        )
        `when`(getPlaceDetailUseCase(query)).thenReturn(
            PlaceDetailView(
                id = 17,
                provider = "KAKAO",
                externalPlaceId = "1234",
                name = "퍼머넌트해비탯",
                address = "경기 용인시",
                latitude = BigDecimal("37.5"),
                longitude = BigDecimal("127.0"),
                category = "카페",
                phoneNumber = null,
                thumbnailUrl = null,
                thumbnailParsingStatus = PlaceThumbnailParsingStatusView.PENDING,
                bookmarked = true,
                memo = null,
                posts = PlacePostPageView(
                    items = listOf(
                        PlacePostView(
                            postId = 21,
                            title = "연결 게시물",
                            authorIdentifier = "author",
                            representativeMedia = null,
                            savedAt = Instant.parse("2026-09-20T00:00:00Z"),
                            groups = emptyList(),
                        ),
                    ),
                    page = 0,
                    size = 6,
                    totalElements = 7,
                    totalPages = 2,
                    hasNext = true,
                ),
            ),
        )

        mockMvc.get("/api/v1/places/17/posts").andExpect {
            status { isOk() }
            jsonPath("$.success.items[0].postId") { value(21) }
            jsonPath("$.success.size") { value(6) }
            jsonPath("$.success.totalElements") { value(7) }
            jsonPath("$.success.hasNext") { value(true) }
        }

        verify(getPlaceDetailUseCase)(query)
    }

    @Test
    fun `returns matching places from the current users saved places`() {
        val query = SearchSavedPlacesUseCase.Query(
            userId = TEST_USER_ID,
            keyword = "카페",
            page = 0,
            size = 20,
            groupId = 3,
        )
        `when`(searchSavedPlacesUseCase(query)).thenReturn(
            SavedPlaceSearchPageView(
                items = listOf(
                    savedSearchItem(),
                ),
                groups = listOf(
                    SavedPlaceSearchGroupView(
                        id = 3,
                        name = "서울 카페",
                        color = "YELLOW",
                        matchedPlaceCount = 1,
                    ),
                ),
                page = 0,
                size = 20,
                totalElements = 1,
                totalPages = 1,
                hasNext = false,
            ),
        )

        mockMvc.get("/api/v1/places/saved/search?query=카페&groupId=3&page=0&size=20")
            .andExpect {
                status { isOk() }
                jsonPath("$.success.items[0].name") { value("카페 누크") }
                jsonPath("$.success.items[0].address") { value("서울 성동구 연무장길 1") }
                jsonPath("$.success.items[0].latitude") { value(37.541234) }
                jsonPath("$.success.items[0].longitude") { value(127.055678) }
                jsonPath("$.success.items[0].category") { value("카페") }
                jsonPath("$.success.items[0].thumbnailUrl") { value("https://cdn.example.com/place.jpg") }
                jsonPath("$.success.items[0].id") { value(17) }
                jsonPath("$.success.items[0].accessType") { value("OWNED") }
                jsonPath("$.success.items[0].shareToken") { value(null) }
                jsonPath("$.success.groups[0].id") { value(3) }
                jsonPath("$.success.groups[0].name") { value("서울 카페") }
                jsonPath("$.success.groups[0].color") { value("YELLOW") }
                jsonPath("$.success.groups[0].matchedPlaceCount") { value(1) }
                jsonPath("$.success.totalElements") { value(1) }
                jsonPath("$.success.hasNext") { value(false) }
            }

        verify(searchSavedPlacesUseCase)(query)
    }

    @Test
    fun `updates a place bookmark without a post identifier`() {
        mockMvc.patch("/api/v1/places/17/bookmark") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"bookmarked":false}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.resultType") { value("SUCCESS") }
        }

        verify(updatePlaceBookmarkUseCase)(
            UpdatePlaceBookmarkUseCase.Command(
                userId = TEST_USER_ID,
                placeId = 17,
                bookmarked = false,
            ),
        )
    }

    @Test
    fun `updates a place memo`() {
        mockMvc.patch("/api/v1/places/17/memo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"memo":"대표 메뉴는 라자냐"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.resultType") { value("SUCCESS") }
        }

        verify(updatePlaceMemoUseCase)(
            UpdatePlaceMemoUseCase.Command(
                userId = TEST_USER_ID,
                placeId = 17,
                memo = "대표 메뉴는 라자냐",
            ),
        )
    }

    @Test
    fun `clears a place memo with a null body`() {
        mockMvc.patch("/api/v1/places/17/memo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"memo":null}"""
        }.andExpect {
            status { isOk() }
        }

        verify(updatePlaceMemoUseCase)(
            UpdatePlaceMemoUseCase.Command(userId = TEST_USER_ID, placeId = 17, memo = null),
        )
    }

    @Test
    fun `rejects an overlong place memo`() {
        mockMvc.patch("/api/v1/places/17/memo") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"memo":"${"x".repeat(2001)}"}"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.error.errorCode") { value("INVALID_REQUEST") }
        }
    }

    private companion object {
        const val TEST_USER_ID = 1L
    }
}

private fun savedSearchItem(
    name: String = "카페 누크",
    address: String = "서울 성동구 연무장길 1",
    thumbnailUrl: String? = "https://cdn.example.com/place.jpg",
    accessType: PlaceAccessType = PlaceAccessType.OWNED,
    shareToken: String? = null,
): SavedPlaceSearchItemView = SavedPlaceSearchItemView(
    id = 17,
    name = name,
    address = address,
    category = "카페",
    latitude = BigDecimal("37.541234"),
    longitude = BigDecimal("127.055678"),
    thumbnailUrl = thumbnailUrl,
    accessType = accessType,
    shareToken = shareToken,
)
