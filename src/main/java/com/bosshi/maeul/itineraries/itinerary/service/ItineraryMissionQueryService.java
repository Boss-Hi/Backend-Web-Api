package com.bosshi.maeul.itineraries.itinerary.service;

import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryDay;
import com.bosshi.maeul.itineraries.itinerary.entity.ItinerarySchedule;
import com.bosshi.maeul.itineraries.itinerary.photomission.PhotoMissionService;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryMissions.DepartureMission;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryMissions.PhotoMissionEntry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * 일정에 연결된 미션 조회. 출발 미션은 최초 지점에, 사진 미션은 제목에 장소 키워드가 있는 첫 상세 일정에 딸린다.
 * 기타 미션은 일정 단위라 상세 일정에 딸리지 않는다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ItineraryMissionQueryService {

    private final ItineraryDepartureService departureService;
    private final PhotoMissionService photoMissionService;

    public ItineraryMissions missionsOf(Itinerary itinerary) {
        DepartureMission departure = departureService.firstSchedule(itinerary)
                .flatMap(schedule -> departureService.spotOf(schedule).map(spot -> new DepartureMission(schedule.getId(), spot)))
                .orElse(null);
        List<ItinerarySchedule> schedules = orderedSchedules(itinerary);
        List<PhotoMissionEntry> photos = photoMissionService.forItinerary(itinerary.getId()).stream()
                .map(view -> new PhotoMissionEntry(scheduleIdFor(schedules, view.place().getKeyword()), view))
                .toList();
        return new ItineraryMissions(departure, photos, itinerary.getItineraryMissionMappings().stream().findFirst().orElse(null));
    }

    private static Long scheduleIdFor(List<ItinerarySchedule> schedules, String keyword) {
        return schedules.stream()
                .filter(schedule -> schedule.getTitle() != null && schedule.getTitle().contains(keyword))
                .map(ItinerarySchedule::getId)
                .findFirst()
                .orElse(null);
    }

    /** 일차, 순서대로 */
    private static List<ItinerarySchedule> orderedSchedules(Itinerary itinerary) {
        if (itinerary.getItineraryDays() == null) {
            return List.of();
        }
        return itinerary.getItineraryDays().stream()
                .filter(day -> day.getDayNumber() != null && day.getItinerarySchedules() != null)
                .sorted(Comparator.comparing(ItineraryDay::getDayNumber))
                .flatMap(day -> day.getItinerarySchedules().stream()
                        .filter(schedule -> schedule.getSequence() != null)
                        .sorted(Comparator.comparing(ItinerarySchedule::getSequence)))
                .toList();
    }
}
