package com.bosshi.maeul.itineraries.itinerary.response;

import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus;
import com.bosshi.maeul.itineraries.openapi.entity.Tour;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 내 일정 목록의 일정 하나. 일별 일정과 상세 일정은 담지 않으며 상세 조회로 본다.
 *
 * @param status   일정 상태(조회한 날 기준)
 * @param startedAt 출발 시각. 출발 전이면 null
 * @param dayCount 시작일부터 종료일까지 일수
 * @param tour     주축제. 주축제가 없는 일정은 null
 */
public record ItinerarySummaryResponse(
        Long id,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate startDate,
        @JsonFormat(pattern = "yyyy-MM-dd") LocalDate endDate,
        ItineraryStatus status,
        LocalDateTime startedAt,
        int dayCount,
        MainFestival tour
) {

    public static ItinerarySummaryResponse from(Itinerary itinerary, ItineraryStatus state) {
        return new ItinerarySummaryResponse(
                itinerary.getId(),
                itinerary.getStartDate(),
                itinerary.getEndDate(),
                state,
                itinerary.getStartedAt(),
                (int) ChronoUnit.DAYS.between(itinerary.getStartDate(), itinerary.getEndDate()) + 1,
                itinerary.getTour() == null ? null : MainFestival.from(itinerary.getTour()));
    }

    public record MainFestival(String contentId, String title, String firstImage, String addr1) {

        static MainFestival from(Tour tour) {
            return new MainFestival(tour.getContentId(), tour.getTitle(), tour.getFirstImage(), tour.getAddr1());
        }
    }
}
