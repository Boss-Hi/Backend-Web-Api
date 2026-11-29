package com.bosshi.maeul.itineraries.itinerary.response;

import com.bosshi.maeul.itineraries.itinerary.dto.DepartureSpot;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryMissions;
import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryDay;
import com.bosshi.maeul.itineraries.itinerary.entity.ItinerarySchedule;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus;
import com.bosshi.maeul.location.entity.LocationMapping;
import com.bosshi.maeul.itineraries.openapi.response.TourResponse;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Getter
@Builder
public class ItineraryResponse {

    private Long id;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate startDate;

    @JsonFormat(pattern = "yyyy-MM-dd")
    private LocalDate endDate;

    private TourResponse tour;

    /** 일정 상태(조회한 날 기준). 저장된 값이 아니라 종료일과 출발 여부로 정한다 */
    private ItineraryStatus status;

    /** 출발 시각. 출발 전이면 null */
    private LocalDateTime startedAt;

    /** 출발 지점. 상세 조회와 현재 일정 조회에만 채우며, 좌표를 정할 수 없는 일정은 null (출발 미션 없음) */
    private DepartureResponse departure;

    private List<ItineraryDayResponse> days;

    /** 상세 일정에 딸린 미션은 이름만 담는다. 자세한 내용은 일정의 미션 조회로 본다 */
    public static ItineraryResponse from(Itinerary itinerary, ItineraryStatus state, ItineraryMissions missions) {
        if (itinerary == null) {
            return null;
        }

        Map<Long, List<ItineraryMissionsResponse.MissionSummary>> missionsBySchedule = ItineraryMissionsResponse.from(itinerary, missions)
                .missions().stream()
                .filter(mission -> mission.scheduleId() != null)
                .collect(Collectors.groupingBy(ItineraryMissionsResponse.MissionResponse::scheduleId,
                        Collectors.mapping(ItineraryMissionsResponse.MissionResponse::summary, Collectors.toList())));
        DepartureSpot departureSpot = missions.departure() == null ? null : missions.departure().spot();

        List<ItineraryDayResponse> dayResponses = itinerary.getItineraryDays() != null
                ? itinerary.getItineraryDays().stream()
                .map(day -> ItineraryDayResponse.from(day, missionsBySchedule))
                .toList()
                : Collections.emptyList();

        return ItineraryResponse.builder()
                .id(itinerary.getId())
                .startDate(itinerary.getStartDate())
                .endDate(itinerary.getEndDate())
                .tour(TourResponse.from(itinerary.getTour()))
                .status(state)
                .startedAt(itinerary.getStartedAt())
                .departure(departureSpot == null ? null : DepartureResponse.from(departureSpot))
                .days(dayResponses)
                .build();
    }

    @Getter
    @Builder
    public static class DepartureResponse {

        private String name;
        private double latitude;
        private double longitude;
        /** 출발 허용 반경(미터) */
        private int radiusM;

        public static DepartureResponse from(DepartureSpot spot) {
            return DepartureResponse.builder().name(spot.name()).latitude(spot.latitude()).longitude(spot.longitude()).radiusM(spot.radiusM()).build();
        }
    }

    @Getter
    @Builder
    public static class ItineraryDayResponse {

        private Long id;

        @JsonFormat(pattern = "yyyy-MM-dd")
        private LocalDate date;

        private Integer dayNumber;
        private Integer scheduleCount;
        private List<ItineraryScheduleResponse> schedules;

        public static ItineraryDayResponse from(ItineraryDay day) {
            return from(day, null);
        }

        static ItineraryDayResponse from(ItineraryDay day, Map<Long, List<ItineraryMissionsResponse.MissionSummary>> missionsBySchedule) {
            List<ItineraryScheduleResponse> scheduleResponses = day.getItinerarySchedules() != null
                    ? day.getItinerarySchedules().stream()
                    .map(schedule -> ItineraryScheduleResponse.from(schedule, Optional.empty(),
                            missionsBySchedule == null ? null : missionsBySchedule.getOrDefault(schedule.getId(), List.of())))
                    .toList()
                    : Collections.emptyList();

            return ItineraryDayResponse.builder()
                    .id(day.getId())
                    .date(day.getDate())
                    .dayNumber(day.getDayNumber())
                    .scheduleCount(day.getItineraryScheduleCount())
                    .schedules(scheduleResponses)
                    .build();
        }
    }

    @Getter
    @Builder
    public static class ItineraryScheduleResponse {

        private Long id;
        private String type;   // itinerary_schedule_types.code (e.g. "TOUR", "NORMAL")
        private Integer sequence;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime startTime;
        @JsonFormat(pattern = "HH:mm")
        private LocalTime endTime;
        // TOUR 타입
        private TourResponse tour;
        // NORMAL 타입
        private String title;
        private String description;
        private LocationMappingResponse location;
        /** 이 상세 일정에 딸린 미션(이름만). 일정 상세·현재 일정 조회에만 채운다 */
        @JsonInclude(JsonInclude.Include.NON_NULL)
        private List<ItineraryMissionsResponse.MissionSummary> missions;

        public static ItineraryScheduleResponse from(ItinerarySchedule schedule) {
            return from(schedule, Optional.empty());
        }

        public static ItineraryScheduleResponse from(ItinerarySchedule schedule, Optional<LocationMapping> locationOpt) {
            return from(schedule, locationOpt, null);
        }

        static ItineraryScheduleResponse from(ItinerarySchedule schedule, Optional<LocationMapping> locationOpt,
                                              List<ItineraryMissionsResponse.MissionSummary> missions) {
            return ItineraryScheduleResponse.builder()
                    .id(schedule.getId())
                    .type(schedule.getType() != null ? schedule.getType() : null)
                    .sequence(schedule.getSequence())
                    .startTime(schedule.getStartTime())
                    .endTime(schedule.getEndTime())
                    .tour(schedule.getTour() != null ? TourResponse.from(schedule.getTour()) : null)
                    .title(schedule.getTitle())
                    .description(schedule.getDescription())
                    .location(locationOpt.map(LocationMappingResponse::from).orElse(null))
                    .missions(missions)
                    .build();
        }
    }

    @Getter
    @Builder
    public static class LocationMappingResponse {

        private String addressLine1;
        private String addressLine2;
        private String zipcode;
        private Double latitude;
        private Double longitude;
        private String region1Depth;
        private String region2Depth;

        public static LocationMappingResponse from(LocationMapping location) {
            return LocationMappingResponse.builder()
                    .addressLine1(location.getAddressLine1())
                    .addressLine2(location.getAddressLine2())
                    .zipcode(location.getZipcode())
                    .latitude(location.getLatitude())
                    .longitude(location.getLongitude())
                    .region1Depth(location.getRegion1Depth())
                    .region2Depth(location.getRegion2Depth())
                    .build();
        }
    }

}

