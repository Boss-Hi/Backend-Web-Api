package com.bosshi.maeul.itineraries.itinerary.service;

import com.bosshi.maeul.itineraries.itinerary.client.SurveyAnswerClient;
import com.bosshi.maeul.itineraries.itinerary.dto.ItineraryGenerateDTO;
import com.bosshi.maeul.itineraries.itinerary.dto.ItinerarySettings;
import com.bosshi.maeul.itineraries.itinerary.dto.SurveyAnswerInfo;
import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryGenerationSettings;
import com.bosshi.maeul.itineraries.itinerary.event.ItineraryPeriodChangedEvent;
import com.bosshi.maeul.itineraries.itinerary.filter.TourFilteringService;
import com.bosshi.maeul.itineraries.itinerary.generator.impl.ItineraryGeneratorImpl;
import com.bosshi.maeul.itineraries.itinerary.repository.ItineraryRepository;
import com.bosshi.maeul.itineraries.itinerary.request.ItineraryUpdateRequest;
import com.bosshi.maeul.itineraries.itinerary.type.Pace;
import com.bosshi.maeul.itineraries.openapi.entity.Tour;
import com.bosshi.maeul.itineraries.openapi.repository.TourRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 여행 추천 시스템의 핵심 조율 서비스
 * <p>
 * 전체 여행 일정 추천 프로세스를 관리합니다:
 * 1. Trip 생성
 * 2. MainFestival 선택
 * 3. 관광지 필터링
 * 4. AI 일정 생성
 */
@Service
@Slf4j
@Transactional
public class ItineraryService {
    private final TourRepository tourRepository;
    private final TourFilteringService tourFilteringService;
    private final ItineraryRepository itineraryRepository;
    private final ItineraryGeneratorImpl itineraryGenerator;
    private final SurveyAnswerClient surveyAnswerClient;
    private final ApplicationEventPublisher eventPublisher;

    public ItineraryService(
            TourRepository tourRepository,
            TourFilteringService tourFilteringService,
            ItineraryRepository itineraryRepository,
            ItineraryGeneratorImpl itineraryGenerator,
            SurveyAnswerClient surveyAnswerClient,
            ApplicationEventPublisher eventPublisher) {

        this.tourRepository = tourRepository;
        this.tourFilteringService = tourFilteringService;
        this.itineraryRepository = itineraryRepository;
        this.itineraryGenerator = itineraryGenerator;
        this.surveyAnswerClient = surveyAnswerClient;
        this.eventPublisher = eventPublisher;
    }
    /**
     * 사용자가 MainFestival을 선택하고 일정 생성을 요청합니다.
     *
     * @param dto MainFestival 선택 요청
     */
    public Itinerary generateItinerary(ItineraryGenerateDTO dto) throws JsonProcessingException {
        Tour tour = tourRepository.findByContentId(dto.getTourId())
                .orElseThrow(() -> new IllegalArgumentException("관광 정보를 찾을 수 없습니다: " + dto.getTourId()));
        dto.setTour(tour);
        applyPersonalization(dto);
        dto.setRecommendableTours(tourFilteringService.filterTourByCategories(dto));

        Itinerary itinerary = itineraryGenerator.generateItinerary(dto);
        // 생성에 실제로 적용한 값 (요청, 설문, 기본값으로 채워진 뒤의 값)
        itinerary.setGenerationSettings(ItineraryGenerationSettings.builder()
                .itinerary(itinerary)
                .pace(dto.getPace())
                .dayStartTime(dto.getDayStartTime())
                .dayEndTime(dto.getDayEndTime())
                .build());
        Itinerary savedItinerary = itineraryRepository.save(itinerary);
        publishPeriodChanged(savedItinerary);
        log.info(
                "응답 파싱 및 DB 저장 완료: ID={}, 일수={}", savedItinerary.getId(), savedItinerary.getItineraryDays()
                        .size()
        );
        return savedItinerary;
    }

    /**
     * 설문 답변을 가져오고, 페이스와 하루 시간대의 빈 값을 채운다.
     * 페이스는 요청, 설문의 일정 템포, MODERATE 순으로 정한다.
     */
    private void applyPersonalization(ItineraryGenerateDTO dto) {
        List<SurveyAnswerInfo> answers = surveyAnswerClient.findAnswers(dto.getUserId());
        dto.setSurveyAnswers(answers);

        Pace pace = resolvePace(dto.getPace(), answers);
        dto.setPace(pace);
        if (dto.getFilterSettings() != null) {
            dto.getFilterSettings().setMaxVenuesPerDay(pace.maxVenuesPerDay());
        }
        if (dto.getDayStartTime() == null) {
            dto.setDayStartTime(ItineraryGenerateDTO.DEFAULT_DAY_START);
        }
        if (dto.getDayEndTime() == null) {
            dto.setDayEndTime(ItineraryGenerateDTO.DEFAULT_DAY_END);
        }
    }

    /**
     * 일정 설정 화면에서 미리 선택해 둘 값. 요청하지 않았을 때 {@link #generateItinerary} 가 쓰는 값과 같다.
     *
     * @throws com.bosshi.maeul.common.exception.ServiceUnavailableException 설문 답변을 가져오지 못했을 때
     */
    public ItinerarySettings getSettings(Long userId) {
        Pace pace = resolvePace(null, surveyAnswerClient.findAnswers(userId));
        return new ItinerarySettings(pace, ItineraryGenerateDTO.DEFAULT_DAY_START, ItineraryGenerateDTO.DEFAULT_DAY_END);
    }

    /** 요청한 페이스, 설문의 일정 템포, MODERATE 순 */
    private static Pace resolvePace(Pace requested, List<SurveyAnswerInfo> answers) {
        return Optional.ofNullable(requested)
                .or(() -> answers.stream()
                        .map(answer -> Pace.fromSurveyValue(answer.optionValue()))
                        .flatMap(Optional::stream)
                        .findFirst())
                .orElse(Pace.MODERATE);
    }

    public Itinerary findById(Long id) {
        return itineraryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("일정을 찾을 수 없습니다: "));
    }

    public Itinerary getCurrent(Long userId) {
        return itineraryRepository.findFirstByUserIdAndEndDateGreaterThanEqualOrderByStartDateDesc(userId, LocalDate.now())
                .orElseThrow(() -> new IllegalArgumentException("일정을 찾을 수 없습니다: "));
    }

    public Itinerary updateItinerary(Long itineraryId, Long userId, ItineraryUpdateRequest request) {
        Itinerary itinerary = findOwnedItinerary(itineraryId, userId);

        if (request.getStartDate() != null) {
            itinerary.setStartDate(request.getStartDate());
        }
        if (request.getEndDate() != null) {
            itinerary.setEndDate(request.getEndDate());
        }
        validateDateRange(itinerary.getStartDate(), itinerary.getEndDate());

        if (request.getStatus() != null) {
            itinerary.setStatus(request.getStatus());
        }
        if (request.getTourId() != null) {
            Tour tour = tourRepository.findByContentId(request.getTourId())
                    .orElseThrow(() -> new IllegalArgumentException("관광 정보를 찾을 수 없습니다: " + request.getTourId()));
            itinerary.setTour(tour);
        }

        Itinerary saved = itineraryRepository.save(itinerary);
        publishPeriodChanged(saved);
        return saved;
    }

    /** 일정 기간(펫 경험치)을 쓰는 쪽에 일정의 시군구(주축제 기준)와 기간을 알린다 */
    private void publishPeriodChanged(Itinerary itinerary) {
        Tour tour = itinerary.getTour();
        boolean hasRegion = tour != null && hasText(tour.getLDongRegnCd()) && hasText(tour.getLDongSignguCd());
        eventPublisher.publishEvent(new ItineraryPeriodChangedEvent(
                itinerary.getId(),
                itinerary.getUserId(),
                hasRegion ? tour.getLDongRegnCd() : null,
                hasRegion ? tour.getLDongSignguCd() : null,
                itinerary.getStartDate(),
                itinerary.getEndDate(),
                tour != null ? tour.getTitle() : null));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private Itinerary findOwnedItinerary(Long itineraryId, Long userId) {
        Itinerary itinerary = findById(itineraryId);
        if (!itinerary.getUserId().equals(userId)) {
            throw new IllegalArgumentException("해당 일정에 대한 수정 권한이 없습니다.");
        }
        return itinerary;
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("startDate와 endDate는 필수입니다.");
        }
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("endDate는 startDate보다 빠를 수 없습니다.");
        }
    }

}

