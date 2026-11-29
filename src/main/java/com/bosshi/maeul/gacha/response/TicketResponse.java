package com.bosshi.maeul.gacha.response;

import com.bosshi.maeul.gacha.TicketEventType;
import com.bosshi.maeul.gacha.dto.TicketView;
import com.bosshi.maeul.gacha.type.TicketStatus;

import java.time.LocalDateTime;

/**
 * @param eventType     가챠권을 받은 일의 종류
 * @param sourceLabel   받은 곳의 이름. 출처가 기록되기 전에 받은 권은 일의 종류로 만든 기본 문구
 * @param usedStoreName 사용한 매장 이름, 사용하지 않았으면 null
 */
public record TicketResponse(Long id, String code, TicketStatus status, TicketEventType eventType, String sourceLabel,
                             LocalDateTime expiresAt, LocalDateTime usedAt, String usedStoreName, String prizeName,
                             LocalDateTime createdAt) {

    public static TicketResponse from(TicketView view) {
        var ticket = view.ticket();
        return new TicketResponse(ticket.getId(), ticket.getCode(), view.status(), ticket.getEventType(),
                labelOf(ticket.getEventType(), ticket.getSourceLabel()), ticket.getExpiresAt(), ticket.getUsedAt(),
                view.usedStoreName(), view.prizeName(), ticket.getCreatedAt());
    }

    /** 출처 이름이 없으면 일의 종류로 기본 문구를 만든다 */
    public static String labelOf(TicketEventType eventType, String sourceLabel) {
        if (sourceLabel != null && !sourceLabel.isBlank()) {
            return sourceLabel;
        }
        return eventType == TicketEventType.PHOTO_MISSION ? "사진 미션 보상" : "일정 완료 보상";
    }
}
