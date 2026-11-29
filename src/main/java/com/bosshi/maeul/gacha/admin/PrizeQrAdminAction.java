package com.bosshi.maeul.gacha.admin;

import com.bosshi.maeul.gacha.entity.OfflinePrizeKind;
import com.bosshi.maeul.gacha.entity.PrizeQr;
import com.bosshi.maeul.gacha.service.PrizeQrService;
import com.kraftadmin.actions.KraftActionResponse;
import com.kraftadmin.annotations.KraftAdminCustomAction;
import com.kraftadmin.context.KraftActionContext;
import com.kraftadmin.ui_descriptors.ActionTarget;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Component;

import java.util.List;

/** KraftAdmin 의 상품 종류 화면에서 상품 QR 을 발급한다 */
@Component
@RequiredArgsConstructor
public class PrizeQrAdminAction {

    private final PrizeQrService prizeQrService;

    @KraftAdminCustomAction(
            entityClass = OfflinePrizeKind.class,
            name = "issue-prize-qrs",
            label = "상품 QR 발급",
            target = ActionTarget.ROW,
            input = IssuePrizeQrsInput.class,
            inputTitle = "상품 QR 발급",
            inputDescription = "이 상품 종류의 상품 QR 을 한 번에 최대 1000개까지 발급합니다.",
            submitLabel = "발급")
    public KraftActionResponse issue(KraftActionContext context) {
        // devtools 재시작 클래스로더에서는 KraftAdmin 이 만든 입력 객체를 IssuePrizeQrsInput 으로 캐스팅할 수 없어 속성으로 읽는다
        Object count = context.getInput() == null ? null : new BeanWrapperImpl(context.getInput()).getPropertyValue("count");
        if (!(count instanceof Integer issueCount)) {
            return KraftActionResponse.fail("발급할 개수를 입력하세요.").build();
        }
        try {
            List<PrizeQr> qrs = prizeQrService.issue(Long.valueOf(context.id()), issueCount);
            return KraftActionResponse.ok(qrs.size() + "개의 상품 QR 을 발급했습니다.")
                    .payload(qrs.stream().map(PrizeQr::getCode).toList())
                    .build();
        } catch (IllegalArgumentException e) {
            return KraftActionResponse.fail(e.getMessage()).build();
        }
    }
}
