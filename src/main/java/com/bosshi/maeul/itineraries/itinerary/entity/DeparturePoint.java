package com.bosshi.maeul.itineraries.itinerary.entity;

import com.bosshi.maeul.common.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/** 출발 지점. 한국관광공사 좌표가 없는 최초 지점(앵커 장소 등)을 키워드로 찾아 좌표와 반경을 준다. 운영자가 관리한다 */
@Entity
@Table(name = "departure_points")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class DeparturePoint extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 일정 항목 제목에 들어 있어야 하는 장소 키워드 */
    @Column(nullable = false, length = 100)
    private String keyword;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private double latitude;

    @Column(nullable = false)
    private double longitude;

    /** 출발 허용 반경(미터) */
    @Column(name = "radius_m", nullable = false)
    private int radiusM;

    @Column(nullable = false)
    private boolean enabled;
}
