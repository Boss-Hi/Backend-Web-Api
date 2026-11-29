package com.bosshi.maeul.itineraries.itinerary.response;

import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryMissionMapping;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryMissionTaskMapping;
import com.bosshi.maeul.itineraries.itinerary.photomission.PhotoMissionResponse;
import com.bosshi.maeul.itineraries.itinerary.photomission.PhotoMissionStatus;
import com.bosshi.maeul.itineraries.itinerary.service.ItineraryMissions;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryMissionType;
import com.bosshi.maeul.itineraries.itinerary.type.MissionStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 일정에 연결된 미션 전부. 공통 필드(type, id, name, status, scheduleId)와 종류별 상세 하나(departure, photo, task)를 담는다.
 * scheduleId 는 미션이 딸린 상세 일정이며, 기타 미션처럼 일정 단위 미션은 null 이다.
 */
public record ItineraryMissionsResponse(Long itineraryId, List<MissionResponse> missions) {

    /** 상세 일정에 붙여 보여 주는 이름뿐인 미션. 자세한 내용은 미션 조회로 본다 */
    public record MissionSummary(ItineraryMissionType type, Long id, String name) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record MissionResponse(ItineraryMissionType type, Long id, String name, MissionStatus status, Long scheduleId,
                                  DepartureDetail departure, PhotoMissionResponse photo, TaskDetail task) {

        public MissionSummary summary() {
            return new MissionSummary(type, id, name);
        }
    }

    /** 출발 지점과 출발 허용 반경(미터). startedAt 은 출발 전이면 null */
    public record DepartureDetail(String name, double latitude, double longitude, int radiusM, LocalDateTime startedAt) {
    }

    public record TaskDetail(int totalCount, int completedCount,
                             List<CurrentMissionResponse.ItineraryMissionTaskMappingResponse> tasks) {
    }

    public static ItineraryMissionsResponse from(Itinerary itinerary, ItineraryMissions missions) {
        List<MissionResponse> responses = new ArrayList<>();
        if (missions.departure() != null) {
            var departure = missions.departure();
            var spot = departure.spot();
            responses.add(new MissionResponse(ItineraryMissionType.DEPARTURE, itinerary.getId(), "출발 미션",
                    itinerary.getStartedAt() != null ? MissionStatus.COMPLETE : MissionStatus.READY, departure.scheduleId(),
                    new DepartureDetail(spot.name(), spot.latitude(), spot.longitude(), spot.radiusM(), itinerary.getStartedAt()), null, null));
        }
        for (var entry : missions.photos()) {
            PhotoMissionResponse photo = PhotoMissionResponse.from(entry.view());
            responses.add(new MissionResponse(ItineraryMissionType.PHOTO, photo.id(), photo.placeName() + " 사진 미션",
                    photo.status() == PhotoMissionStatus.COMPLETE ? MissionStatus.COMPLETE : MissionStatus.READY, entry.scheduleId(),
                    null, photo, null));
        }
        if (missions.task() != null) {
            responses.add(taskMission(missions.task()));
        }
        return new ItineraryMissionsResponse(itinerary.getId(), responses);
    }

    private static MissionResponse taskMission(ItineraryMissionMapping task) {
        List<ItineraryMissionTaskMapping> tasks = task.getItineraryMissionTaskMappings();
        int completed = (int) tasks.stream().filter(ItineraryMissionTaskMapping::getIsComplete).count();
        MissionStatus status = !tasks.isEmpty() && completed == tasks.size() ? MissionStatus.COMPLETE : MissionStatus.READY;
        return new MissionResponse(ItineraryMissionType.TASK, task.getId(), task.getName(), status, null, null, null,
                new TaskDetail(tasks.size(), completed,
                        tasks.stream().map(CurrentMissionResponse.ItineraryMissionTaskMappingResponse::from).toList()));
    }
}
