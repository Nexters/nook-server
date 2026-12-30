package org.every.nook.api.presentation.place.response

import io.swagger.v3.oas.annotations.media.Schema
import org.every.nook.api.application.place.MapPlaceView
import org.every.nook.api.application.place.PlaceAccessType
import org.every.nook.api.application.place.PlaceCategoryGroup
import org.every.nook.api.application.place.PlaceThumbnailParsingStatusView
import org.every.nook.api.application.place.RecentPlaceSliceView
import org.every.nook.api.application.place.RecentPlaceView
import org.every.nook.api.presentation.place.RecentPlaceCursorCodec
import java.math.BigDecimal

data class MapPlaceResponse(
    @field:Schema(description = "장소 식별자")
    val id: Long,
    @field:Schema(description = "장소명")
    val name: String,
    @field:Schema(description = "장소 지역", nullable = true, example = "서울")
    val city: String?,
    @field:Schema(description = "장소 카테고리", nullable = true)
    val category: String?,
    @field:Schema(description = "장소 카테고리 그룹")
    val categoryGroup: PlaceCategoryGroup,
    @field:Schema(description = "카드 표시 업종. 세부 업종이 없으면 상위 그룹명 또는 기타")
    val displayCategory: String,
    @field:Schema(description = "장소 위도")
    val latitude: BigDecimal,
    @field:Schema(description = "장소 경도")
    val longitude: BigDecimal,
    @field:Schema(description = "대표 그룹 색상 코드", example = "YELLOW")
    val color: String,
    @field:Schema(description = "장소 대표 썸네일 URL", nullable = true)
    val thumbnailUrl: String?,
    @field:Schema(description = "장소 썸네일 파싱 상태")
    val thumbnailParsingStatus: PlaceThumbnailParsingStatusView,
    @field:Schema(description = "장소 대표 태그 목록(최대 4개)")
    val tags: List<String>,
    @field:Schema(description = "장소 접근 유형. 공유 그룹 구독으로만 접근하는 장소는 SHARED입니다.")
    val accessType: PlaceAccessType,
    @field:Schema(
        description = "공유 그룹 접근 토큰. accessType이 SHARED일 때만 내려가고 내 장소면 null입니다.",
        nullable = true,
    )
    val shareToken: String?,
    @field:Schema(description = "선택된 공유 아카이브 소유자 프로필. 최대 3개")
    val sharedOwnerProfiles: List<SharedPlaceOwnerProfileResponse> = emptyList(),
) {
    companion object {
        fun from(view: MapPlaceView): MapPlaceResponse = MapPlaceResponse(
            id = view.id,
            name = view.name,
            city = view.city,
            category = view.category,
            categoryGroup = view.categoryDisplay.group,
            displayCategory = view.categoryDisplay.label,
            latitude = view.latitude,
            longitude = view.longitude,
            color = view.color,
            thumbnailUrl = view.thumbnailUrl,
            thumbnailParsingStatus = view.thumbnailParsingStatus,
            tags = view.tags,
            accessType = view.accessType,
            shareToken = view.shareToken,
            sharedOwnerProfiles = view.sharedOwnerProfiles.map { SharedPlaceOwnerProfileResponse(it.profileImageUrl) },
        )
    }
}

data class RecentPlaceSliceResponse(
    @field:Schema(description = "최근 저장 공간 목록")
    val items: List<RecentPlaceResponse>,
    @field:Schema(description = "다음 목록 조회 cursor", nullable = true)
    val nextCursor: String?,
    @field:Schema(description = "다음 목록 존재 여부")
    val hasNext: Boolean,
    @field:Schema(description = "선택한 아카이브 조건의 전체 장소 수. 중복 장소는 한 번 집계하며 cursor·size와 무관")
    val totalCount: Long,
) {
    companion object {
        fun from(view: RecentPlaceSliceView): RecentPlaceSliceResponse = RecentPlaceSliceResponse(
            items = view.items.map(RecentPlaceResponse::from),
            nextCursor = view.nextCursor?.let(RecentPlaceCursorCodec::encode),
            hasNext = view.hasNext,
            totalCount = view.totalCount,
        )
    }
}

data class RecentPlaceResponse(
    @field:Schema(description = "장소 식별자")
    val id: Long,
    @field:Schema(description = "장소명")
    val name: String,
    @field:Schema(description = "장소 지역", nullable = true, example = "서울")
    val city: String?,
    @field:Schema(description = "장소 주소")
    val address: String,
    @field:Schema(description = "장소 카테고리", nullable = true)
    val category: String?,
    @field:Schema(description = "장소 카테고리 그룹")
    val categoryGroup: PlaceCategoryGroup,
    @field:Schema(description = "카드 표시 업종. 세부 업종이 없으면 상위 그룹명 또는 기타")
    val displayCategory: String,
    @field:Schema(description = "장소 위도")
    val latitude: BigDecimal,
    @field:Schema(description = "장소 경도")
    val longitude: BigDecimal,
    @field:Schema(description = "장소 대표 썸네일 URL", nullable = true)
    val thumbnailUrl: String?,
    @field:Schema(description = "장소 썸네일 파싱 상태")
    val thumbnailParsingStatus: PlaceThumbnailParsingStatusView,
    @field:Schema(description = "장소 대표 태그 목록(최대 4개)")
    val tags: List<String>,
    @field:Schema(description = "장소 접근 유형. 공유 그룹 구독으로만 접근하는 장소는 SHARED입니다.")
    val accessType: PlaceAccessType,
    @field:Schema(
        description = "공유 그룹 접근 토큰. accessType이 SHARED일 때만 내려가고 내 장소면 null입니다.",
        nullable = true,
    )
    val shareToken: String?,
    @field:Schema(description = "선택된 공유 아카이브 소유자 프로필. 최대 3개")
    val sharedOwnerProfiles: List<SharedPlaceOwnerProfileResponse> = emptyList(),
) {
    companion object {
        fun from(view: RecentPlaceView): RecentPlaceResponse = RecentPlaceResponse(
            id = view.id,
            name = view.name,
            city = if (view.city == "서울특별시") "서울" else view.city,
            address = view.address,
            category = view.category,
            categoryGroup = view.categoryDisplay.group,
            displayCategory = view.categoryDisplay.label,
            latitude = view.latitude,
            longitude = view.longitude,
            thumbnailUrl = view.thumbnailUrl,
            thumbnailParsingStatus = view.thumbnailParsingStatus,
            tags = view.tags,
            accessType = view.accessType,
            shareToken = view.shareToken,
            sharedOwnerProfiles = view.sharedOwnerProfiles.map { SharedPlaceOwnerProfileResponse(it.profileImageUrl) },
        )
    }
}

data class SharedPlaceOwnerProfileResponse(
    @field:Schema(description = "소유자의 프로필 이미지 URL. 기본 프로필은 null", nullable = true)
    val profileImageUrl: String?,
)
