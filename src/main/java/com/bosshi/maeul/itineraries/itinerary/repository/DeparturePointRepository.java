package com.bosshi.maeul.itineraries.itinerary.repository;

import com.bosshi.maeul.itineraries.itinerary.entity.DeparturePoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DeparturePointRepository extends JpaRepository<DeparturePoint, Long> {
    List<DeparturePoint> findByEnabledTrueAndDeletedAtIsNull();
}
