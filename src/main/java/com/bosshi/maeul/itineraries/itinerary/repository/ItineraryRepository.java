package com.bosshi.maeul.itineraries.itinerary.repository;

import com.bosshi.maeul.itineraries.itinerary.entity.Itinerary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ItineraryRepository extends JpaRepository<Itinerary, Long> {
    /** 아직 출발하지 않은 일정만 출발로 바꾼다. 같은 일정을 동시에 눌러도 한 번만 바뀐다 */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE Itinerary i SET i.startedAt = :now, i.status = com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus.IN_PROGRESS "
            + "WHERE i.id = :id AND i.startedAt IS NULL")
    int markStarted(@Param("id") Long id, @Param("now") LocalDateTime now);

    // 내 일정 목록: 전체, 종료(종료일 지남), 진행 중(출발함), 예정(출발 전)
    @EntityGraph(attributePaths = "tour")
    Page<Itinerary> findByUserIdAndDeletedAtIsNull(Long userId, Pageable pageable);

    @EntityGraph(attributePaths = "tour")
    Page<Itinerary> findByUserIdAndDeletedAtIsNullAndEndDateBefore(Long userId, LocalDate today, Pageable pageable);

    @EntityGraph(attributePaths = "tour")
    Page<Itinerary> findByUserIdAndDeletedAtIsNullAndEndDateGreaterThanEqualAndStartedAtIsNotNull(Long userId, LocalDate today, Pageable pageable);

    @EntityGraph(attributePaths = "tour")
    Page<Itinerary> findByUserIdAndDeletedAtIsNullAndEndDateGreaterThanEqualAndStartedAtIsNull(Long userId, LocalDate today, Pageable pageable);

    // endDate가 현재 날짜(currentDate)보다 크거나 같은 일정 중에서
    // 시작일이 가장 최근인 일정 하나를 가져옵니다.
    // FETCH JOIN을 통해 매핑 테이블과 실제 미션 정보를 한 번에 로딩
    @Query("SELECT i FROM Itinerary i " +
            "LEFT JOIN FETCH i.itineraryMissionMappings imm " +
            "LEFT JOIN FETCH imm.mission m " +
            "WHERE i.userId = :userId AND i.endDate >= :currentDate " +
            "ORDER BY i.createdAt DESC LIMIT 1")
    Optional<Itinerary> findFirstByUserIdAndEndDateGreaterThanEqualOrderByStartDateDesc(
            @Param("userId") Long userId,
            @Param("currentDate") LocalDate currentDate
    );
}

