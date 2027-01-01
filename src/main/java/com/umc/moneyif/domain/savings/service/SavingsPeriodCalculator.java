package com.umc.moneyif.domain.savings.service;

import java.time.LocalDate;
import java.time.YearMonth;
import org.springframework.stereotype.Component;

@Component
public class SavingsPeriodCalculator {

    public PeriodDates calculateFirstPeriod(LocalDate today, Integer savingDay, boolean monthEnd) {
        YearMonth endMonth = YearMonth.from(today);
        LocalDate endDate = savingDate(endMonth, savingDay, monthEnd);
        // 저축일 당일까지 현재 기간에 포함하고, 다음 날부터 다음 기간으로 넘어감
        if (today.isAfter(endDate)) {
            endMonth = endMonth.plusMonths(1);
            endDate = savingDate(endMonth, savingDay, monthEnd);
        }
        // 가입 전 기록도 받을 수 있도록 가입일이 아닌 직전 저축일 다음 날부터 시작함
        LocalDate startDate = savingDate(endMonth.minusMonths(1), savingDay, monthEnd)
                .plusDays(1);
        return new PeriodDates(startDate, endDate);
    }

    /** 현재 날짜가 아닌 직전 마감일을 기준으로 한 기간씩 이어서 계산한다. */
    public PeriodDates calculateNextPeriod(LocalDate previousEndDate,
            Integer savingDay, boolean monthEnd) {
        YearMonth nextEndMonth = YearMonth.from(previousEndDate).plusMonths(1);
        return new PeriodDates(previousEndDate.plusDays(1),
                savingDate(nextEndMonth, savingDay, monthEnd));
    }

    private LocalDate savingDate(YearMonth month, Integer savingDay, boolean monthEnd) {
        // 29~31일처럼 해당 월에 없는 날짜는 그 달 말일로 보정함
        return monthEnd ? month.atEndOfMonth()
                : month.atDay(Math.min(savingDay, month.lengthOfMonth()));
    }

    public record PeriodDates(LocalDate startDate, LocalDate endDate) {}
}
