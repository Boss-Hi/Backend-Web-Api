package com.bosshi.maeul.itineraries.itinerary.service;

import com.bosshi.maeul.itineraries.itinerary.entity.DeparturePoint;
import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryDay;
import com.bosshi.maeul.itineraries.itinerary.entity.ItinerarySchedule;
import com.bosshi.maeul.itineraries.itinerary.photomission.PhotoMission;
import com.bosshi.maeul.itineraries.itinerary.photomission.PhotoMissionPlace;
import com.bosshi.maeul.itineraries.itinerary.photomission.PhotoMissionService;
import com.bosshi.maeul.itineraries.itinerary.repository.DeparturePointRepository;
import com.bosshi.maeul.itineraries.itinerary.repository.ItineraryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("ItineraryMissionQueryService 일정에 연결된 미션")
class ItineraryMissionQueryServiceTest {

    private final DeparturePointRepository pointRepository = mock(DeparturePointRepository.class);
    private final PhotoMissionService photoMissionService = mock(PhotoMissionService.class);
    private final ItineraryMissionQueryService service = new ItineraryMissionQueryService(
            new ItineraryDepartureService(mock(ItineraryRepository.class), pointRepository, true, 150), photoMissionService);

    @Test
    @DisplayName("출발 미션은 첫째 날 첫 상세 일정에, 사진 미션은 제목에 장소 키워드가 있는 첫 상세 일정에 딸린다")
    void missionsAttachToSchedules() {
        ItinerarySchedule first = ItinerarySchedule.builder().id(1L).type("NORMAL").title("동탄 호수공원").sequence(1).build();
        ItinerarySchedule tomb = ItinerarySchedule.builder().id(2L).type("NORMAL").title("융건릉 산책").sequence(2).build();
        ItinerarySchedule tombAgain = ItinerarySchedule.builder().id(3L).type("NORMAL").title("융건릉 기념품").sequence(1).build();
        ItineraryDay day1 = ItineraryDay.builder().dayNumber(1).itinerarySchedules(List.of(tomb, first)).build();
        ItineraryDay day2 = ItineraryDay.builder().dayNumber(2).itinerarySchedules(List.of(tombAgain)).build();
        Itinerary itinerary = Itinerary.builder().id(12L).userId(7L).startDate(LocalDate.of(2026, 11, 29)).endDate(LocalDate.of(2026, 11, 30))
                .itineraryDays(List.of(day2, day1)).build();
        when(pointRepository.findByEnabledTrueAndDeletedAtIsNull()).thenReturn(List.of(
                DeparturePoint.builder().keyword("호수공원").name("동탄 호수공원").latitude(37.17).longitude(127.1).radiusM(300).enabled(true).build()));
        PhotoMissionPlace tombPlace = PhotoMissionPlace.builder().id(5L).keyword("융건릉").name("융건릉").build();
        PhotoMissionPlace lostPlace = PhotoMissionPlace.builder().id(6L).keyword("없는곳").name("없는곳").build();
        when(photoMissionService.forItinerary(12L)).thenReturn(List.of(
                new PhotoMissionService.MissionView(PhotoMission.builder().id(21L).placeId(5L).build(), tombPlace, List.of(), 5),
                new PhotoMissionService.MissionView(PhotoMission.builder().id(22L).placeId(6L).build(), lostPlace, List.of(), 5)));

        ItineraryMissions missions = service.missionsOf(itinerary);

        assertThat(missions.departure().scheduleId()).isEqualTo(1L);
        assertThat(missions.photos()).extracting(ItineraryMissions.PhotoMissionEntry::scheduleId).containsExactly(2L, null);
        assertThat(missions.task()).isNull();
    }
}
