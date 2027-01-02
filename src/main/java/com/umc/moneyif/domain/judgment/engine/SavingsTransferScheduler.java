package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.service.SavingsPeriodCalculator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 내일부터 분석 종료일까지 저축일마다 빠질 금액을 구한다. */
@Component
@RequiredArgsConstructor
public class SavingsTransferScheduler {

    private final SavingsPeriodCalculator periodCalculator;

    /**
     * 이번 기간은 남은 저축(목표 − 기록액)이, 다음 기간부터는 목표 전액이 저축일에 빠진다.
     * 오늘이 저축일이면 남은 저축이 있어도 빼지 않는다.
     *
     * @param plan          저축 설정. 저축 목표가 없으면 null
     * @param currentPeriod 오늘이 속한 기간. 저축일이 지났는데 정산 전이면 없어서 null
     * @param savedAmount   이번 기간에 기록한 저축 합계
     */
    public List<SavingsTransfer> schedule(SavingsPlan plan, SavingsPeriod currentPeriod,
            long savedAmount, LocalDate today, LocalDate endDate) {
        List<SavingsTransfer> transfers = new ArrayList<>();
        if (plan == null) {
            return transfers;
        }

        LocalDate savingDate;
        if (currentPeriod == null) {
            // 이번 기간의 목표와 기록을 알 수 없으므로 다음 저축일에 목표 전액이 빠진다고 본다.
            savingDate = savingDateFrom(today, plan);
        } else {
            savingDate = currentPeriod.getPeriodEndDate();
            if (!currentPeriod.isRest() && savingDate.isAfter(today) && !savingDate.isAfter(endDate)) {
                // 목표를 넘겨 저축했으면 더 빠질 금액이 없다.
                addIfPositive(transfers, savingDate, currentPeriod.getTargetAmount() - savedAmount);
            }
            // 저축일을 바꿨어도 다음 기간은 마감 다음 달의 새 저축일까지다.
            savingDate = savingDateFrom(savingDate.plusMonths(1).withDayOfMonth(1), plan);
        }

        // 쉬기 예약은 아직 만들어지지 않은 첫 기간에만 적용한다.
        boolean rest = plan.isNextRest();
        while (!savingDate.isAfter(endDate)) {
            if (!rest && savingDate.isAfter(today)) {
                addIfPositive(transfers, savingDate, plan.getMonthlyAmount());
            }
            rest = false;
            savingDate = savingDateFrom(savingDate.plusDays(1), plan);
        }
        return transfers;
    }

    private LocalDate savingDateFrom(LocalDate date, SavingsPlan plan) {
        return periodCalculator.calculateFirstPeriod(date, plan.getSavingDay(), plan.isMonthEnd())
                .endDate();
    }

    private void addIfPositive(List<SavingsTransfer> transfers, LocalDate savingDate, long amount) {
        if (amount > 0) {
            transfers.add(new SavingsTransfer(savingDate, amount));
        }
    }
}
