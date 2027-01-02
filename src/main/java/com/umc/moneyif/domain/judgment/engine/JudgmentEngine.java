package com.umc.moneyif.domain.judgment.engine;

import java.time.LocalDate;

/** 소비 판정 계산. 계산만 하고, 저장과 하루 횟수 제한은 부르는 쪽이 맡는다. */
public interface JudgmentEngine {

    /**
     * 구매일에 소비했을 때의 한도와 상태를 부를 때마다 새로 계산한다.
     * 오늘은 한국 시간 기준이다.
     *
     * <p>다음 경우에는 BaseException을 던진다.
     * <ul>
     *   <li>잔액이나 하루 생활비가 없음: 409, FINANCE_409_1
     *   <li>구매일이 오늘부터 12개월을 넘음: 400, {@link JudgmentEngineErrorCode#PURCHASE_DATE_TOO_FAR}
     *   <li>구매일이 지난 날짜임: 400, {@link JudgmentEngineErrorCode#PURCHASE_DATE_PAST}
     *   <li>금액이 0원 이하이거나 10억 원을 넘음: 400, FINANCE_400_1
     * </ul>
     *
     * @param memberId     회원 ID
     * @param amount       소비 금액(원)
     * @param purchaseDate 구매 예정일
     */
    JudgmentResult judge(Long memberId, long amount, LocalDate purchaseDate);
}
