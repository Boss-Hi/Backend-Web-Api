package com.bosshi.maeul.gacha.admin;

import lombok.Getter;
import lombok.Setter;

/** KraftAdmin 상품 QR 발급 액션의 입력 */
@Getter
@Setter
public class IssuePrizeQrsInput {

    /** 발급할 상품 QR 개수 */
    private Integer count;
}
