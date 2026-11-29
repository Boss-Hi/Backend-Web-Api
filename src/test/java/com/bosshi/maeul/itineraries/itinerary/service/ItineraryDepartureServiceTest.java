package com.bosshi.maeul.itineraries.itinerary.service;

import com.bosshi.maeul.itineraries.itinerary.dto.DepartureSpot;
import com.bosshi.maeul.itineraries.itinerary.entity.DeparturePoint;
import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryDay;
import com.bosshi.maeul.itineraries.itinerary.entity.ItinerarySchedule;
import com.bosshi.maeul.itineraries.itinerary.repository.DeparturePointRepository;
import com.bosshi.maeul.itineraries.itinerary.repository.ItineraryRepository;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus;
import com.bosshi.maeul.itineraries.openapi.entity.Tour;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@DisplayName("ItineraryDepartureService 출발 미션")
class ItineraryDepartureServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 29, 10, 0);
    private static final double PARK_LAT = 37.170202124;
    private static final double PARK_LNG = 127.1077069973;

    private final ItineraryRepository itineraryRepository = mock(ItineraryRepository.class);
    private final DeparturePointRepository pointRepository = mock(DeparturePointRepository.class);
    private final Clock clock = Clock.fixed(NOW.toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    private ItineraryDepartureService service = new ItineraryDepartureService(itineraryRepository, pointRepository, true, 150, clock);

    private Itinerary itinerary;

    @BeforeEach
    void setUp() {
        // 일정: 첫째 날 첫 지점은 앵커 장소(좌표 없음, 제목만), 둘째 지점은 좌표가 있는 한국관광공사 장소
        ItinerarySchedule anchor = ItinerarySchedule.builder().id(1L).type("NORMAL").title("동탄 호수공원·동탄역").sequence(1).build();
        ItinerarySchedule second = ItinerarySchedule.builder().id(2L).tour(Tour.builder().contentId("9").title("융건릉").mapX(126.9892).mapY(37.2081).build()).sequence(2).build();
        ItineraryDay day1 = ItineraryDay.builder().id(1L).dayNumber(1).itinerarySchedules(List.of(second, anchor)).build();
        ItineraryDay day2 = ItineraryDay.builder().id(2L).dayNumber(2).itinerarySchedules(List.of()).build();
        itinerary = Itinerary.builder().id(12L).userId(7L).startDate(LocalDate.of(2026, 11, 29)).endDate(LocalDate.of(2026, 11, 30))
                .itineraryDays(List.of(day2, day1)).build();
        when(itineraryRepository.findById(12L)).thenReturn(Optional.of(itinerary));
        when(pointRepository.findByEnabledTrueAndDeletedAtIsNull()).thenReturn(List.of(
                DeparturePoint.builder().keyword("호수공원").name("동탄 호수공원·동탄역").latitude(PARK_LAT).longitude(PARK_LNG).radiusM(300).enabled(true).build()));
        when(itineraryRepository.markStarted(anyLong(), any())).thenAnswer(call -> {
            itinerary.setStartedAt(call.getArgument(1));
            itinerary.setStatus(ItineraryStatus.IN_PROGRESS);
            return 1;
        });
    }

    @Test
    @DisplayName("출발 지점은 첫째 날의 순서가 가장 빠른 상세 일정이고, 좌표가 없으면 키워드 표에서 찾는다")
    void spotIsFirstScheduleOfFirstDay() {
        Optional<DepartureSpot> spot = service.departureSpot(itinerary);

        assertThat(spot).contains(new DepartureSpot("동탄 호수공원·동탄역", PARK_LAT, PARK_LNG, 300));
    }

    @Test
    @DisplayName("첫 지점이 좌표가 있는 한국관광공사 장소면 그 좌표와 기본 반경을 쓰고, 좌표도 키워드도 없으면 출발 지점이 없다")
    void spotFromTourCoordinatesOrNone() {
        itinerary.getItineraryDays().get(1).getItinerarySchedules().getFirst().setSequence(0);
        assertThat(service.departureSpot(itinerary)).contains(new DepartureSpot("융건릉", 37.2081, 126.9892, 150));

        ItinerarySchedule unknown = ItinerarySchedule.builder().id(3L).type("NORMAL").title("이름 모를 가게").sequence(0).build();
        Itinerary other = Itinerary.builder().id(13L).userId(7L).startDate(itinerary.getStartDate()).endDate(itinerary.getEndDate())
                .itineraryDays(List.of(ItineraryDay.builder().dayNumber(1).itinerarySchedules(List.of(unknown)).build())).build();
        assertThat(service.departureSpot(other)).isEmpty();
        assertThat(service.departureSpot(Itinerary.builder().itineraryDays(List.of()).build())).isEmpty();
    }

    @Test
    @DisplayName("출발 지점 반경 안이고 일정 기간이면 출발 시각을 기록하고 IN_PROGRESS 가 된다")
    void startRecordsDeparture() {
        Itinerary started = service.start(7L, 12L, 37.1710, 127.1080);

        verify(itineraryRepository).markStarted(12L, NOW);
        assertThat(started.getStartedAt()).isEqualTo(NOW);
        assertThat(started.getStatus()).isEqualTo(ItineraryStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("이미 출발한 일정은 아무것도 바꾸지 않고 처음 시각을 돌려준다 (위치가 멀어도 거절하지 않는다)")
    void startIsIdempotent() {
        LocalDateTime first = NOW.minusHours(3);
        itinerary.setStartedAt(first);

        Itinerary again = service.start(7L, 12L, 37.5665, 126.9780);

        assertThat(again.getStartedAt()).isEqualTo(first);
        verify(itineraryRepository, never()).markStarted(anyLong(), any());
    }

    @Test
    @DisplayName("반경 밖이면 거절하고, 위치 검사를 끄면 서울에서도 출발한다")
    void startRejectsFarLocationUnlessVerificationOff() {
        assertThatThrownBy(() -> service.start(7L, 12L, 37.5665, 126.9780)).hasMessageContaining("출발 지점 근처");
        verify(itineraryRepository, never()).markStarted(anyLong(), any());

        service = new ItineraryDepartureService(itineraryRepository, pointRepository, false, 150, clock);
        assertThat(service.start(7L, 12L, 37.5665, 126.9780).getStartedAt()).isEqualTo(NOW);
    }

    @Test
    @DisplayName("일정 기간 밖, 남의 일정, 없는 일정, 출발 지점이 없는 일정은 거절한다")
    void startRejectsInvalidCases() {
        itinerary.setStartDate(LocalDate.of(2026, 11, 30));
        itinerary.setEndDate(LocalDate.of(2026, 12, 1));
        assertThatThrownBy(() -> service.start(7L, 12L, PARK_LAT, PARK_LNG)).hasMessageContaining("일정 기간에만");

        itinerary.setStartDate(LocalDate.of(2026, 11, 29));
        assertThatThrownBy(() -> service.start(8L, 12L, PARK_LAT, PARK_LNG)).hasMessageContaining("일정을 찾을 수 없습니다");
        assertThatThrownBy(() -> service.start(7L, 99L, PARK_LAT, PARK_LNG)).hasMessageContaining("일정을 찾을 수 없습니다");

        when(pointRepository.findByEnabledTrueAndDeletedAtIsNull()).thenReturn(List.of());
        itinerary.getItineraryDays().get(1).getItinerarySchedules().getFirst().setSequence(9);
        itinerary.getItineraryDays().get(1).getItinerarySchedules().get(1).setTour(null);
        assertThatThrownBy(() -> service.start(7L, 12L, PARK_LAT, PARK_LNG)).hasMessageContaining("출발 지점을 정할 수 없는");
        verify(itineraryRepository, never()).markStarted(anyLong(), any());
    }
}
