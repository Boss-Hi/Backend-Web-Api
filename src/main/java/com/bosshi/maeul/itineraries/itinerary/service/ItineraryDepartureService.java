package com.bosshi.maeul.itineraries.itinerary.service;

import com.bosshi.maeul.itineraries.itinerary.dto.DepartureSpot;
import com.bosshi.maeul.itineraries.itinerary.entity.DeparturePoint;
import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import com.bosshi.maeul.itineraries.itinerary.entity.ItineraryDay;
import com.bosshi.maeul.itineraries.itinerary.entity.ItinerarySchedule;
import com.bosshi.maeul.itineraries.itinerary.repository.DeparturePointRepository;
import com.bosshi.maeul.itineraries.itinerary.repository.ItineraryRepository;
import com.bosshi.maeul.itineraries.openapi.entity.Tour;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.Optional;

/**
 * 출발 미션. 사용자가 일정의 최초 지점(첫째 날 첫 상세 일정의 장소)에서 출발을 누르면 서버가 출발 시각을 기록한다.
 * 한 일정에 한 번만 되고, 다시 눌러도 처음 시각을 그대로 돌려준다.
 */
@Service
@Transactional
public class ItineraryDepartureService {

    private final ItineraryRepository itineraryRepository;
    private final DeparturePointRepository departurePointRepository;
    private final boolean verifyLocation;
    private final int defaultRadiusM;
    private final Clock clock;

    @Autowired
    public ItineraryDepartureService(ItineraryRepository itineraryRepository, DeparturePointRepository departurePointRepository,
                                     @Value("${departure.verify-location:true}") boolean verifyLocation,
                                     @Value("${departure.default-radius-m:150}") int defaultRadiusM) {
        this(itineraryRepository, departurePointRepository, verifyLocation, defaultRadiusM, Clock.systemDefaultZone());
    }

    ItineraryDepartureService(ItineraryRepository itineraryRepository, DeparturePointRepository departurePointRepository,
                              boolean verifyLocation, int defaultRadiusM, Clock clock) {
        this.itineraryRepository = itineraryRepository;
        this.departurePointRepository = departurePointRepository;
        this.verifyLocation = verifyLocation;
        this.defaultRadiusM = defaultRadiusM;
        this.clock = clock;
    }

    /**
     * 일정의 출발 지점. 최초 지점이 좌표가 있는 한국관광공사 장소면 그 좌표를, 아니면 제목 키워드가 맞는 출발 지점 표를 쓴다.
     * 좌표를 정할 수 없으면 비어 있고, 그 일정에는 출발 미션이 없다.
     */
    @Transactional(readOnly = true)
    public Optional<DepartureSpot> departureSpot(Itinerary itinerary) {
        return firstSchedule(itinerary).flatMap(this::spotOf);
    }

    /** 출발을 기록하고 갱신된 일정을 돌려준다. 이미 출발했으면 아무것도 바꾸지 않는다 */
    public Itinerary start(Long userId, Long itineraryId, double lat, double lng) {
        Itinerary itinerary = itineraryRepository.findById(itineraryId)
                .filter(found -> found.getUserId().equals(userId) && !found.isDeleted())
                .orElseThrow(() -> new IllegalArgumentException("일정을 찾을 수 없습니다: " + itineraryId));
        if (itinerary.getStartedAt() != null) {
            return itinerary;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        if (today.isBefore(itinerary.getStartDate()) || today.isAfter(itinerary.getEndDate())) {
            throw new IllegalArgumentException("일정 기간에만 출발할 수 있습니다.");
        }
        DepartureSpot spot = departureSpot(itinerary)
                .orElseThrow(() -> new IllegalArgumentException("출발 지점을 정할 수 없는 일정입니다."));
        if (verifyLocation && distanceMeters(lat, lng, spot.latitude(), spot.longitude()) > spot.radiusM()) {
            throw new IllegalArgumentException("출발 지점 근처에서 눌러 주세요.");
        }
        itineraryRepository.markStarted(itineraryId, now);
        return itineraryRepository.findById(itineraryId).orElseThrow();
    }

    private Optional<ItinerarySchedule> firstSchedule(Itinerary itinerary) {
        if (itinerary.getItineraryDays() == null) {
            return Optional.empty();
        }
        return itinerary.getItineraryDays().stream()
                .filter(day -> day.getDayNumber() != null && day.getItinerarySchedules() != null)
                .min(Comparator.comparing(ItineraryDay::getDayNumber))
                .flatMap(day -> day.getItinerarySchedules().stream()
                        .filter(schedule -> schedule.getSequence() != null)
                        .min(Comparator.comparing(ItinerarySchedule::getSequence)));
    }

    private Optional<DepartureSpot> spotOf(ItinerarySchedule schedule) {
        Tour tour = schedule.getTour();
        if (tour != null && hasCoordinates(tour)) {
            return Optional.of(new DepartureSpot(tour.getTitle(), tour.getMapY(), tour.getMapX(), defaultRadiusM));
        }
        String title = schedule.getTitle() != null ? schedule.getTitle() : tour != null ? tour.getTitle() : null;
        if (title == null) {
            return Optional.empty();
        }
        return departurePointRepository.findByEnabledTrueAndDeletedAtIsNull().stream()
                .filter(point -> title.contains(point.getKeyword()))
                .findFirst()
                .map(ItineraryDepartureService::toSpot);
    }

    private static DepartureSpot toSpot(DeparturePoint point) {
        return new DepartureSpot(point.getName(), point.getLatitude(), point.getLongitude(), point.getRadiusM());
    }

    private static boolean hasCoordinates(Tour tour) {
        return tour.getMapX() != null && tour.getMapY() != null && tour.getMapX() != 0 && tour.getMapY() != 0;
    }

    /** 두 좌표 사이 거리(미터). Haversine */
    static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 6_371_000 * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }
}
