package com.bosshi.maeul.gacha.response;

import com.bosshi.maeul.gacha.TicketEventType;
import com.bosshi.maeul.gacha.dto.TicketView;
import com.bosshi.maeul.gacha.entity.GachaTicket;
import com.bosshi.maeul.gacha.type.TicketStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("TicketResponse 출처 이름")
class TicketResponseTest {

    private static GachaTicket ticket(TicketEventType type, String label) {
        return GachaTicket.builder().id(1L).code("GT-a").eventType(type).sourceLabel(label).expiresAt(LocalDateTime.of(2026, 12, 1, 0, 0)).build();
    }

    @Test
    @DisplayName("저장된 출처 이름을 그대로 보여 주고, 없으면 일의 종류로 기본 문구를 만든다")
    void labelFallsBackToEventType() {
        TicketResponse named = TicketResponse.from(new TicketView(ticket(TicketEventType.PHOTO_MISSION, "정조효공원·융건릉"), TicketStatus.USABLE, null, null));
        TicketResponse oldPhoto = TicketResponse.from(new TicketView(ticket(TicketEventType.PHOTO_MISSION, null), TicketStatus.USABLE, null, null));
        TicketResponse oldCompletion = TicketResponse.from(new TicketView(ticket(TicketEventType.ITINERARY_COMPLETION, " "), TicketStatus.USED, null, "더온전히 정조효공원점"));

        assertThat(named.sourceLabel()).isEqualTo("정조효공원·융건릉");
        assertThat(oldPhoto.sourceLabel()).isEqualTo("사진 미션 보상");
        assertThat(oldCompletion.sourceLabel()).isEqualTo("일정 완료 보상");
        assertThat(oldCompletion.usedStoreName()).isEqualTo("더온전히 정조효공원점");
        assertThat(oldCompletion.eventType()).isEqualTo(TicketEventType.ITINERARY_COMPLETION);
    }
}
