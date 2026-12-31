package com.umc.moneyif.domain.judgment.engine;

/** 소비 금액 P를 세 한도와 비교한 결과. 이름은 judgment.status 컬럼에 그대로 저장된다. */
public enum JudgmentStatus {
    /** 안전: P ≤ C1 */
    SAFE,
    /** 저축 침범: C1 < P ≤ C2. 저축 목표가 없으면 C1과 C2가 같아 나오지 않는다. */
    SAVING_BREACH,
    /** 마지노선 침범: C2 < P ≤ C3 */
    FLOOR_BREACH,
    /** 잔고 부족: P > C3 */
    INSUFFICIENT
}
