package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.domain.finance.constant.AmountLimit;
import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import com.umc.moneyif.domain.finance.exception.FinanceErrorCode;
import com.umc.moneyif.domain.finance.repository.FinanceProfileRepository;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.BalanceSource;
import com.umc.moneyif.global.exception.BaseException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 입력을 검사하고 회원의 재정 정보로 판정한다. 결과는 저장하지 않는다. */
@Service
@RequiredArgsConstructor
public class JudgmentEngineService implements JudgmentEngine {

    private static final int MAX_MONTHS = 12;

    private final DailyBalanceService dailyBalanceService;
    private final FinanceProfileRepository financeProfileRepository;
    private final JudgmentCalculator calculator;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public JudgmentResult judge(Long memberId, long amount, LocalDate purchaseDate) {
        validate(amount, purchaseDate);

        List<DailyBalance> dailyBalances = dailyBalanceService.calculate(memberId, purchaseDate);
        FinanceProfile profile = financeProfileRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BaseException(FinanceErrorCode.PROFILE_REQUIRED));
        return calculator.calculate(dailyBalances,
                new BalanceSource(profile.getBalance(), profile.getBalanceEnteredOn()),
                profile.getFloorAmount(), amount, purchaseDate);
    }

    private void validate(long amount, LocalDate purchaseDate) {
        if (amount <= 0 || amount > AmountLimit.MAX_AMOUNT) {
            throw new BaseException(FinanceErrorCode.INVALID_AMOUNT);
        }
        LocalDate today = LocalDate.now(clock);
        if (purchaseDate.isBefore(today)) {
            throw new BaseException(JudgmentEngineErrorCode.PURCHASE_DATE_PAST);
        }
        if (purchaseDate.isAfter(today.plusMonths(MAX_MONTHS))) {
            throw new BaseException(JudgmentEngineErrorCode.PURCHASE_DATE_TOO_FAR);
        }
    }
}
