package com.umc.moneyif.domain.judgment.engine;

/**
 * 판정 결과. 필드는 judgment 테이블의 컬럼과 하나씩 대응한다.
 *
 * @param status             status 컬럼
 * @param limitC1            저축을 지키며 쓸 수 있는 한도. 음수도 그대로 돌려준다.
 * @param limitC2            저축을 멈추면 쓸 수 있는 한도. 음수도 그대로 돌려준다.
 * @param limitC3            통장을 다 쓰면 쓸 수 있는 한도. 음수도 그대로 돌려준다.
 * @param requiredAdjustment 필요 조정액. max(0, 소비 금액 − C1)
 * @param detail             result_json 컬럼에 통째로 저장할 상세 결과
 */
public record JudgmentResult(
    JudgmentStatus status,
    long limitC1,
    long limitC2,
    long limitC3,
    long requiredAdjustment,
    JudgmentDetail detail
) {
}
