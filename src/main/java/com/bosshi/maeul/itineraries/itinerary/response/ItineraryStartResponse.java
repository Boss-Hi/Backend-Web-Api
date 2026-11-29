package com.bosshi.maeul.itineraries.itinerary.response;

import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus;

import java.time.LocalDateTime;

/** 출발 결과. 이미 출발한 일정이면 처음 출발한 시각이다 */
public record ItineraryStartResponse(Long itineraryId, ItineraryStatus status, LocalDateTime startedAt) {

    public static ItineraryStartResponse from(Itinerary itinerary) {
        return new ItineraryStartResponse(itinerary.getId(), itinerary.getStatus(), itinerary.getStartedAt());
    }
}
