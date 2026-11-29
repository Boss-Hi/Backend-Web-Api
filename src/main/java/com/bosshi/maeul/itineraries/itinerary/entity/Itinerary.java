package com.bosshi.maeul.itineraries.itinerary.entity;

import com.bosshi.maeul.common.entity.BaseEntity;
import com.bosshi.maeul.itineraries.itinerary.type.ItineraryStatus;
import com.bosshi.maeul.itineraries.openapi.entity.Tour;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * AI(Gemini)가 생성한 여행 일정을 나타내는 도메인 모델
 * <p>
 * Itinerary는 Trip에 대한 구체적인 일별 추천 일정을 포함합니다.
 */
@Entity
@Table(name = "itineraries")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EntityListeners(AuditingEntityListener.class)
public class Itinerary extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 여행 시작일
     */
    @Column(nullable = false)
    @JsonFormat(pattern = "yyyyMMdd")
    private LocalDate startDate;

    /**
     * 여행 종료일
     */
    @Column(nullable = false)
    @JsonFormat(pattern = "yyyyMMdd")
    private LocalDate endDate;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "status", nullable = false, length = 16)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private ItineraryStatus status = ItineraryStatus.READY;

    /**
     * 출발 시각. 사용자가 최초 지점에서 출발 미션을 누른 때이며, 출발 전에는 null
     */
    @Column(name = "started_at")
    private java.time.LocalDateTime startedAt;

    /**
     * 일정 생성에 적용한 설정. 이 설정이 생기기 전에 만든 일정은 null
     */
    @OneToOne(mappedBy = "itinerary", cascade = CascadeType.ALL, orphanRemoval = true)
    private ItineraryGenerationSettings generationSettings;

    /**
     * 주축제 (사용자가 선택한 중심 축제)
     */
    @OneToOne(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JoinColumn(name = "tour_id")
    private Tour tour;

    /**
     * 여행의 일별 일정
     */
    @OneToMany(mappedBy = "itinerary", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ItineraryDay> itineraryDays;

    /**
     * 여행의 필터 설정
     */
    /*@OneToOne(cascade = CascadeType.ALL, fetch = FetchType.EAGER)
    @JoinColumn(name = "filter_settings_id")
    private FilterSettings filterSettings;*/

    @OneToMany(mappedBy = "itinerary", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<ItineraryMissionMapping> itineraryMissionMappings = new ArrayList<>();

    /**
     * 일정 상태. 종료일이 지났으면 종료, 그 전에 출발했으면 진행 중, 아니면 예정이다.
     * 저장된 status 는 종료로 바뀌지 않으므로 응답에는 이 값을 쓴다.
     */
    public ItineraryStatus stateOn(LocalDate today) {
        if (endDate.isBefore(today)) {
            return ItineraryStatus.ENDED;
        }
        return startedAt != null ? ItineraryStatus.IN_PROGRESS : ItineraryStatus.READY;
    }

    @Transient
    public List<Mission> getMissions() {
        return this.itineraryMissionMappings.stream()
                .map(ItineraryMissionMapping::getMission)
                .toList();
    }
}

