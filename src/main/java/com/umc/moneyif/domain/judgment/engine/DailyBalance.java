package com.umc.moneyif.domain.judgment.engine;

import java.time.LocalDate;

/**
 * 하루 마감 잔액. 음수도 그대로 담는다.
 *
 * @param date           날짜
 * @param stoppingSaving 저축을 멈출 때의 잔액(N)
 * @param keepingSaving  저축을 계획대로 할 때의 잔액(S)
 */
public record DailyBalance(LocalDate date, long stoppingSaving, long keepingSaving) {
}
