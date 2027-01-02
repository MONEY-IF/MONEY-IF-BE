package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.finance.exception.FinanceErrorCode;
import com.umc.moneyif.domain.finance.repository.FinanceProfileRepository;
import com.umc.moneyif.domain.finance.repository.FixedExpenseRepository;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.finance.repository.PlannedExpenseRepository;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.global.exception.BaseException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원의 재정 정보와 저축 정보를 읽어 날짜별 잔액을 계산한다. 결과는 저장하지 않는다. */
@Service
@RequiredArgsConstructor
public class DailyBalanceService {

    private static final int MONTHS_AFTER_PURCHASE = 3;
    private static final int MAX_MONTHS = 12;

    private final FinanceProfileRepository financeProfileRepository;
    private final IncomeRepository incomeRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final PlannedExpenseRepository plannedExpenseRepository;
    private final SavingsPlanRepository savingsPlanRepository;
    private final SavingsPeriodRepository savingsPeriodRepository;
    private final SavingsRecordRepository savingsRecordRepository;
    private final SavingsTransferScheduler transferScheduler;
    private final DailyBalanceCalculator calculator;
    private final Clock clock;

    /**
     * 소비하지 않을 때의 날짜별 잔액을 오늘부터 날짜순으로 돌려준다.
     * 구매일 뒤 3개월까지이고, 예정지출이 더 멀면 그날까지, 최대 오늘부터 12개월까지 계산한다.
     * 잔액이나 하루 생활비가 없으면 PROFILE_REQUIRED 오류를 던진다.
     *
     * @param purchaseDate 구매 예정일. 오늘부터 12개월 안의 날짜여야 하며 부르는 쪽에서 확인한다.
     */
    @Transactional(readOnly = true)
    public List<DailyBalance> calculate(Long memberId, LocalDate purchaseDate) {
        FinanceProfile profile = financeProfileRepository.findByMember_MemberId(memberId)
                .filter(p -> p.getBalance() != null && p.getDailyLivingCost() != null)
                .orElseThrow(() -> new BaseException(FinanceErrorCode.PROFILE_REQUIRED));
        List<PlannedExpense> plannedExpenses =
                plannedExpenseRepository.findAllByMember_MemberId(memberId);

        LocalDate today = LocalDate.now(clock);
        LocalDate endDate = endDate(today, purchaseDate, plannedExpenses);
        return calculator.calculate(today, endDate,
                profile.getBalance(), profile.getDailyLivingCost(),
                incomeRepository.findAllByMember_MemberId(memberId),
                fixedExpenseRepository.findAllByMember_MemberId(memberId),
                plannedExpenses, findTransfers(memberId, today, endDate));
    }

    private LocalDate endDate(LocalDate today, LocalDate purchaseDate,
            List<PlannedExpense> plannedExpenses) {
        // 구매일까지만 보면 구매한 뒤 다음 수입 전에 잔액이 모자라는 것을 놓친다.
        LocalDate endDate = purchaseDate.plusMonths(MONTHS_AFTER_PURCHASE);
        for (PlannedExpense expense : plannedExpenses) {
            endDate = later(endDate, expense.getPlannedDate());
        }
        LocalDate maxDate = today.plusMonths(MAX_MONTHS);
        return endDate.isAfter(maxDate) ? maxDate : endDate;
    }

    private LocalDate later(LocalDate a, LocalDate b) {
        return a.isAfter(b) ? a : b;
    }

    private List<SavingsTransfer> findTransfers(Long memberId, LocalDate today, LocalDate endDate) {
        SavingsPlan plan = savingsPlanRepository.findByMember_MemberId(memberId).orElse(null);
        SavingsPeriod period = savingsPeriodRepository.findByMemberAndSavedOn(memberId, today)
                .orElse(null);
        long savedAmount = period == null ? 0
                : savingsRecordRepository.sumAmountByPeriodId(period.getSavingsPeriodId());
        return transferScheduler.schedule(plan, period, savedAmount, today, endDate);
    }
}
