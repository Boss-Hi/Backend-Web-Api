package com.bosshi.maeul.itineraries.itinerary.controller;

import com.bosshi.maeul.auth.CustomUserDetails;
import com.bosshi.maeul.common.response.ApiResponse;
import com.bosshi.maeul.itineraries.itinerary.dto.ItineraryGenerateDTO;
import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.request.ItineraryGenerateRequest;
import com.bosshi.maeul.itineraries.itinerary.request.ItineraryStartRequest;
import com.bosshi.maeul.itineraries.itinerary.response.ItineraryMissionsResponse;
import com.bosshi.maeul.itineraries.itinerary.response.ItineraryStartResponse;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryMissionQueryService;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryDepartureService;
import com.bosshi.maeul.itineraries.itinerary.response.ItinerarySettingsResponse;
import com.bosshi.maeul.itineraries.itinerary.response.ItineraryResponse;
import com.bosshi.maeul.itineraries.itinerary.response.ItinerarySummaryResponse;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryMissionService;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryService;
import com.fasterxml.jackson.core.JsonProcessingException;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 여행 추천 REST API 컨트롤러
 * <p>
 * 여행 일정 추천 시스템의 API 엔드포인트를 제공합니다.
 */
@RestController
@RequestMapping("/api/itinerary")
@RequiredArgsConstructor
@Slf4j
public class ItineraryController {
    private final ItineraryService itineraryService;
    private final ItineraryMissionService itineraryMissionService;
    private final ItineraryDepartureService departureService;
    private final ItineraryMissionQueryService missionQueryService;

    /**
     * 내 일정 목록 (시작일 최신순). state(READY, IN_PROGRESS, ENDED)를 주면 그 일정 상태만, 없으면 전부.
     * page(0부터), size(기본 20)로 나눠 조회한다
     */
    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Page<ItinerarySummaryResponse>>> index(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @RequestParam(required = false) ItineraryStatus state,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<Itinerary> itineraries = itineraryService.findMine(userDetails.getId(), state, pageable);
        return ApiResponse.success(itineraries.map(itinerary ->
                ItinerarySummaryResponse.from(itinerary, itineraryService.stateOf(itinerary))));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ItineraryResponse>> show(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long id
    ) {
        Itinerary itinerary = itineraryService.getOwned(userDetails.getId(), id);
        return ApiResponse.success(detail(itinerary));
    }

    /**
     * 일정 설정 화면의 페이스 선택지와 시간대 기본값. 미리 선택해 둘 페이스는 사용자의 설문 일정 템포를 따른다.
     */
    @GetMapping("/settings")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ItinerarySettingsResponse>> settings(@AuthenticationPrincipal CustomUserDetails userDetails) {
        return ApiResponse.success(ItinerarySettingsResponse.from(itineraryService.getSettings(userDetails.getId())));
    }

    /**
     * @param request MainFestival
     * @return 생성 요청 결과
     */
    @PostMapping("/generate")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<Long>> generate(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @Valid @RequestBody ItineraryGenerateRequest request
    ) throws JsonProcessingException {
        ItineraryGenerateDTO dto = ItineraryGenerateDTO.builder()
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .tourId(request.getTourId())
                .userId(userDetails.getId())
                .pace(request.getPace())
                .dayStartTime(request.getDayStartTime())
                .dayEndTime(request.getDayEndTime())
                .selectedCategories(List.of("VE06", "EV02", "AC01"))
                .filterSettings(new ItineraryGenerateDTO.FilterSettingsRequest(
                        5,
                        25,
                        true
                ))
                .build();

        // 일정 생성
        Itinerary itinerary = itineraryService.generateItinerary(dto);

        itineraryMissionService.generateMissionsForItinerary(itinerary);

        return ApiResponse.success("일정 생성 요청이 성공적으로 처리되었습니다.", itinerary.getId());
    }

    @GetMapping("/current")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ItineraryResponse>> current(@AuthenticationPrincipal CustomUserDetails userDetails) {
        Itinerary itinerary = itineraryService.getCurrent(userDetails.getId());
        return ApiResponse.success(detail(itinerary));
    }

    private ItineraryResponse detail(Itinerary itinerary) {
        return ItineraryResponse.from(itinerary, itineraryService.stateOf(itinerary), missionQueryService.missionsOf(itinerary));
    }

    /**
     * 일정에 연결된 미션 전부(출발 미션, 사진 미션, 기타 미션). 상세 일정에 딸린 것은 scheduleId 로 구분한다.
     */
    @GetMapping("/{id}/missions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ItineraryMissionsResponse>> missions(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long id
    ) {
        Itinerary itinerary = itineraryService.getOwned(userDetails.getId(), id);
        return ApiResponse.success(ItineraryMissionsResponse.from(itinerary, missionQueryService.missionsOf(itinerary)));
    }

    /**
     * 출발 미션. 일정의 최초 지점에서 출발을 눌러 일정을 시작한다. 이미 출발했으면 처음 시각을 그대로 돌려준다.
     */
    @PostMapping("/{id}/start")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ItineraryStartResponse>> start(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long id,
            @Valid @RequestBody ItineraryStartRequest request
    ) {
        Itinerary itinerary = departureService.start(userDetails.getId(), id, request.getLat(), request.getLng());
        return ApiResponse.success(ItineraryStartResponse.from(itinerary));
    }

    /*@PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ApiResponse<ItineraryResponse>> update(
            @AuthenticationPrincipal CustomUserDetails userDetails,
            @PathVariable Long id,
            @RequestBody ItineraryUpdateRequest request
    ) {
        Itinerary itinerary = itineraryService.updateItinerary(id, userDetails.getId(), request);
        return ApiResponse.success(ItineraryResponse.from(itinerary));
    }*/

}


