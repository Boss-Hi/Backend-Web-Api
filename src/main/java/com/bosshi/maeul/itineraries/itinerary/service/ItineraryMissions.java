package com.bosshi.maeul.itineraries.itinerary.service;

import com.bosshi.maeul.itineraries.itinerary.dto.DepartureSpot;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryMissionMapping;
import com.bosshi.maeul.itineraries.itinerary.photomission.PhotoMissionService;

import java.util.List;

/**
 * 일정에 연결된 미션 전부.
 *
 * @param departure 출발 미션. 출발 지점을 정할 수 없는 일정은 null
 * @param photos    사진 미션과 그것이 딸린 상세 일정. 상세 일정을 찾지 못하면 scheduleId 는 null
 * @param task      기타 미션(일정 단위 과제 체크리스트). 없으면 null
 */
public record ItineraryMissions(DepartureMission departure, List<PhotoMissionEntry> photos, ItineraryMissionMapping task) {

    /** 출발 미션과 그것이 딸린 상세 일정(최초 지점) */
    public record DepartureMission(Long scheduleId, DepartureSpot spot) {
    }

    public record PhotoMissionEntry(Long scheduleId, PhotoMissionService.MissionView view) {
    }
}
