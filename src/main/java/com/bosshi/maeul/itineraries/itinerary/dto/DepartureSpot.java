package com.bosshi.maeul.itineraries.itinerary.dto;

/** 일정의 출발 지점: 이름, 좌표, 출발 허용 반경(미터) */
public record DepartureSpot(String name, double latitude, double longitude, int radiusM) {
}
