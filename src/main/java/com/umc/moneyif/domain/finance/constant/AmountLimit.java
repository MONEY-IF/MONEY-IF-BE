package com.umc.moneyif.domain.finance.constant;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 금액 입력 범위. 정책 3-10이 확정되면 이 값만 바꾼다. */
@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class AmountLimit {

    /** 한 번에 입력할 수 있는 최대 금액(원). 10억 원까지 허용한다. */
    public static final long MAX_AMOUNT = 1_000_000_000L;
}
