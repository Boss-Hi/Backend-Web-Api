package com.bosshi.maeul.itineraries.itinerary.service;

import com.bosshi.maeul.common.exception.ServiceUnavailableException;
import com.bosshi.maeul.itineraries.itinerary.client.SurveyAnswerClient;
import com.bosshi.maeul.itineraries.itinerary.dto.ItineraryGenerateDTO;
import com.bosshi.maeul.itineraries.itinerary.dto.SurveyAnswerInfo;
import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.event.ItineraryPeriodChangedEvent;
import com.bosshi.maeul.itineraries.itinerary.filter.TourFilteringService;
import com.bosshi.maeul.itineraries.itinerary.generator.impl.ItineraryGeneratorImpl;
import com.bosshi.maeul.itineraries.itinerary.repository.ItineraryRepository;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus;
import com.bosshi.maeul.itineraries.itinerary.type.Pace;
import com.bosshi.maeul.itineraries.openapi.entity.Tour;
import com.bosshi.maeul.itineraries.openapi.repository.TourRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("ItineraryService 일정 생성 설정 테스트")
class ItineraryServiceTest {

    private final SurveyAnswerClient surveyAnswerClient = mock(SurveyAnswerClient.class);
    private final ItineraryGeneratorImpl router = mock(ItineraryGeneratorImpl.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final ItineraryRepository repository = mock(ItineraryRepository.class);
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 29);
    private ItineraryService service;

    @BeforeEach
    void setUp() throws Exception {
        TourRepository tourRepository = mock(TourRepository.class);
        when(tourRepository.findByContentId("1")).thenReturn(Optional.of(
                Tour.builder().contentId("1").title("서울 불꽃축제").lDongRegnCd("11").lDongSignguCd("110").build()));
        TourFilteringService filtering = mock(TourFilteringService.class);
        when(filtering.filterTourByCategories(any())).thenReturn(List.of());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(router.generateItinerary(any())).thenAnswer(invocation -> {
            ItineraryGenerateDTO dto = invocation.getArgument(0);
            return Itinerary.builder().id(5L).userId(dto.getUserId()).tour(dto.getTour())
                    .startDate(dto.getStartDate()).endDate(dto.getEndDate()).itineraryDays(new ArrayList<>()).build();
        });
        ZoneId zone = ZoneId.of("Asia/Seoul");
        Clock clock = Clock.fixed(TODAY.atTime(12, 0).atZone(zone).toInstant(), zone);
        service = new ItineraryService(tourRepository, filtering, repository, router, surveyAnswerClient, eventPublisher, clock);
    }

    @Test
    @DisplayName("일정 상태: 종료일 당일까지는 출발 여부로 예정과 진행 중을 가르고, 종료일이 지나면 출발과 관계없이 종료다")
    void stateFromEndDateAndDeparture() {
        LocalDateTime departed = TODAY.minusDays(1).atTime(10, 0);

        assertThat(service.stateOf(itinerary(7L, TODAY, null))).isEqualTo(ItineraryStatus.READY);
        assertThat(service.stateOf(itinerary(7L, TODAY, departed))).isEqualTo(ItineraryStatus.IN_PROGRESS);
        assertThat(service.stateOf(itinerary(7L, TODAY.minusDays(1), null))).isEqualTo(ItineraryStatus.ENDED);
        assertThat(service.stateOf(itinerary(7L, TODAY.minusDays(1), departed))).isEqualTo(ItineraryStatus.ENDED);
    }

    @Test
    @DisplayName("상세 조회는 본인의 지우지 않은 일정만 돌려주고, 남의 일정과 지운 일정은 없는 일정으로 다룬다")
    void getOwnedOnlyReturnsOwnLiveItinerary() {
        Itinerary own = itinerary(7L, TODAY, null);
        Itinerary deleted = itinerary(7L, TODAY, null);
        deleted.softDelete();
        when(repository.findById(1L)).thenReturn(Optional.of(own));
        when(repository.findById(2L)).thenReturn(Optional.of(deleted));

        assertThat(service.getOwned(7L, 1L)).isSameAs(own);
        assertThatThrownBy(() -> service.getOwned(8L, 1L)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.getOwned(7L, 2L)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Itinerary itinerary(Long userId, LocalDate endDate, LocalDateTime startedAt) {
        return Itinerary.builder().userId(userId).startDate(endDate.minusDays(1)).endDate(endDate).startedAt(startedAt).build();
    }

    @Test
    @DisplayName("요청한 페이스와 시간대를 그대로 쓰고, 설문 템포보다 요청이 우선한다")
    void requestValuesWin() throws Exception {
        when(surveyAnswerClient.findAnswers(7L)).thenReturn(List.of(answer("relaxed")));
        ItineraryGenerateDTO dto = dto(Pace.PACKED, LocalTime.of(8, 0), LocalTime.of(20, 0));

        service.generateItinerary(dto);

        assertThat(dto.getPace()).isEqualTo(Pace.PACKED);
        assertThat(dto.getFilterSettings().getMaxVenuesPerDay()).isNull();
        assertThat(dto.getDayStartTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(dto.getDayEndTime()).isEqualTo(LocalTime.of(20, 0));
    }

    @Test
    @DisplayName("생성에 적용한 페이스와 하루 시간대를 일정에 담아 저장한다")
    void savesAppliedSettings() throws Exception {
        when(surveyAnswerClient.findAnswers(7L)).thenReturn(List.of(answer("relaxed")));

        Itinerary explicit = service.generateItinerary(dto(Pace.PACKED, LocalTime.of(8, 0), LocalTime.of(20, 0)));
        assertThat(explicit.getGenerationSettings().getItinerary()).isSameAs(explicit);
        assertThat(explicit.getGenerationSettings().getPace()).isEqualTo(Pace.PACKED);
        assertThat(explicit.getGenerationSettings().getDayStartTime()).isEqualTo(LocalTime.of(8, 0));
        assertThat(explicit.getGenerationSettings().getDayEndTime()).isEqualTo(LocalTime.of(20, 0));

        Itinerary resolved = service.generateItinerary(dto(null, null, null));
        assertThat(resolved.getGenerationSettings().getPace()).isEqualTo(Pace.RELAXED);
        assertThat(resolved.getGenerationSettings().getDayStartTime()).isEqualTo(LocalTime.of(9, 30));
        assertThat(resolved.getGenerationSettings().getDayEndTime()).isEqualTo(LocalTime.of(22, 30));
    }

    @Test
    @DisplayName("저장한 일정의 주축제 시도·시군구 코드와 기간으로 일정 기간 이벤트를 보낸다")
    void publishesPeriodWithMainFestivalRegion() throws Exception {
        when(surveyAnswerClient.findAnswers(7L)).thenReturn(List.of());
        ItineraryGenerateDTO dto = dto(null, null, null);

        service.generateItinerary(dto);

        verify(eventPublisher).publishEvent(new ItineraryPeriodChangedEvent(5L, 7L, "11", "110", dto.getStartDate(), dto.getEndDate(), "서울 불꽃축제"));
    }

    @Test
    @DisplayName("요청에 페이스가 없으면 설문의 일정 템포를 쓴다")
    void surveyTempoFillsMissingPace() throws Exception {
        when(surveyAnswerClient.findAnswers(7L)).thenReturn(List.of(answer("coffee"), answer("relaxed")));
        ItineraryGenerateDTO dto = dto(null, null, null);

        service.generateItinerary(dto);

        assertThat(dto.getPace()).isEqualTo(Pace.RELAXED);
        assertThat(dto.getFilterSettings().getMaxVenuesPerDay()).isEqualTo(3);
        assertThat(dto.getSurveyAnswers()).hasSize(2);
    }

    @Test
    @DisplayName("페이스도 설문 템포도 없으면 MODERATE 와 기본 시간대 09:30~22:30 을 쓴다")
    void defaultsApply() throws Exception {
        when(surveyAnswerClient.findAnswers(7L)).thenReturn(List.of());
        ItineraryGenerateDTO dto = dto(null, null, null);

        service.generateItinerary(dto);

        assertThat(dto.getPace()).isEqualTo(Pace.MODERATE);
        assertThat(dto.getFilterSettings().getMaxVenuesPerDay()).isEqualTo(5);
        assertThat(dto.getDayStartTime()).isEqualTo(LocalTime.of(9, 30));
        assertThat(dto.getDayEndTime()).isEqualTo(LocalTime.of(22, 30));
    }

    @Test
    @DisplayName("설문 답변을 가져오지 못하면 일정 생성을 시작하지 않고 실패한다")
    void surveyFailureStopsGeneration() throws Exception {
        when(surveyAnswerClient.findAnswers(7L)).thenThrow(new ServiceUnavailableException("설문 조회 실패"));

        assertThatThrownBy(() -> service.generateItinerary(dto(null, null, null)))
                .isInstanceOf(ServiceUnavailableException.class);
        verify(router, never()).generateItinerary(any());
    }

    @Test
    @DisplayName("설정 화면의 기본 페이스는 설문 일정 템포를, 없으면 MODERATE 를 쓰고 시간대는 09:30~22:30 이다")
    void settingsDefaults() {
        when(surveyAnswerClient.findAnswers(7L)).thenReturn(List.of(answer("coffee"), answer("packed")));
        assertThat(service.getSettings(7L).defaultPace()).isEqualTo(Pace.PACKED);

        when(surveyAnswerClient.findAnswers(8L)).thenReturn(List.of());
        var settings = service.getSettings(8L);
        assertThat(settings.defaultPace()).isEqualTo(Pace.MODERATE);
        assertThat(settings.defaultDayStartTime()).isEqualTo(LocalTime.of(9, 30));
        assertThat(settings.defaultDayEndTime()).isEqualTo(LocalTime.of(22, 30));
    }

    @Test
    @DisplayName("설정 화면도 설문 답변을 가져오지 못하면 실패한다")
    void settingsFailWhenSurveyUnavailable() {
        when(surveyAnswerClient.findAnswers(7L)).thenThrow(new ServiceUnavailableException("설문 조회 실패"));

        assertThatThrownBy(() -> service.getSettings(7L)).isInstanceOf(ServiceUnavailableException.class);
    }

    private static SurveyAnswerInfo answer(String optionValue) {
        return new SurveyAnswerInfo("질문", "라벨", null, optionValue);
    }

    private static ItineraryGenerateDTO dto(Pace pace, LocalTime start, LocalTime end) {
        return ItineraryGenerateDTO.builder()
                .tourId("1").userId(7L)
                .startDate(LocalDate.of(2026, 11, 10)).endDate(LocalDate.of(2026, 11, 11))
                .pace(pace).dayStartTime(start).dayEndTime(end)
                .filterSettings(new ItineraryGenerateDTO.FilterSettingsRequest(5, 25, true))
                .build();
    }
}
