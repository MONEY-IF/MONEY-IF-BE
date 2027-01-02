package com.umc.moneyif.domain.judgment.engine;

import java.time.LocalDate;

/** 저축일에 통장에서 빠질 저축 금액. */
public record SavingsTransfer(LocalDate savingDate, long amount) {
}
