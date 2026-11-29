package com.bosshi.maeul.gacha.admin;

import com.bosshi.maeul.gacha.entity.PrizeQr;
import com.bosshi.maeul.gacha.service.PrizeQrService;
import com.kraftadmin.actions.KraftActionResponse;
import com.kraftadmin.context.KraftActionContext;
import com.kraftadmin.context.KraftAdminContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("PrizeQrAdminAction 테스트")
class PrizeQrAdminActionTest {

    private final PrizeQrService service = mock(PrizeQrService.class);
    private final PrizeQrAdminAction action = new PrizeQrAdminAction(service);

    private KraftActionContext context(Integer count) {
        IssuePrizeQrsInput input = new IssuePrizeQrsInput();
        input.setCount(count);
        return new KraftActionContext("offline-prize-kinds", null, "5", input, mock(KraftAdminContext.class));
    }

    @Test
    @DisplayName("입력한 개수만큼 발급하고 코드를 돌려준다")
    void issues() {
        when(service.issue(5L, 2)).thenReturn(List.of(
                PrizeQr.builder().code("GP-A").build(), PrizeQr.builder().code("GP-B").build()));

        KraftActionResponse response = action.issue(context(2));

        assertThat(response.getSuccess()).isTrue();
        assertThat(response.getPayload()).isEqualTo(List.of("GP-A", "GP-B"));
    }

    @Test
    @DisplayName("서비스가 거절하면 실패 응답이다")
    void failsWhenServiceRejects() {
        when(service.issue(5L, 5000)).thenThrow(new IllegalArgumentException("한 번에 발급할 수 있는 개수는 1~1000 입니다."));

        KraftActionResponse response = action.issue(context(5000));

        assertThat(response.getSuccess()).isFalse();
        assertThat(response.getMessage()).contains("1000");
    }
}
