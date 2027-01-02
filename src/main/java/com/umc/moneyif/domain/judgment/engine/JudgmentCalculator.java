package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.BalanceSource;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.PurchaseDailyBalance;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.Trough;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

/** 날짜별 잔액으로 세 한도를 구하고 소비 금액의 상태를 판정한다. */
@Component
public class JudgmentCalculator {

    /**
     * 구매일부터 잔액이 가장 낮은 날을 기준으로 판정한다.
     * 줄여야 하는 저축, 목표 지연, 모아 예고, 대안은 아직 계산하지 않아 빈 목록이나 null로 둔다.
     * 금액이 long 범위를 넘으면 잘못된 값을 돌려주지 않고 ArithmeticException을 던진다.
     *
     * @param dailyBalances 소비하지 않을 때의 날짜별 잔액. 날짜순이고 구매일을 포함해야 한다.
     */
    public JudgmentResult calculate(List<DailyBalance> dailyBalances, BalanceSource balanceSource,
            long floorAmount, long amount, LocalDate purchaseDate) {
        DailyBalance lowestKeeping = null;
        long lowestStopping = Long.MAX_VALUE;
        for (DailyBalance balance : dailyBalances) {
            if (balance.date().isBefore(purchaseDate)) {
                continue;
            }
            // 가장 낮은 날이 여러 번이면 가장 이른 날을 쓴다.
            if (lowestKeeping == null
                    || balance.keepingSaving() < lowestKeeping.keepingSaving()) {
                lowestKeeping = balance;
            }
            lowestStopping = Math.min(lowestStopping, balance.stoppingSaving());
        }
        if (lowestKeeping == null) {
            throw new IllegalArgumentException("날짜별 잔액에 구매일이 없습니다.");
        }

        long limitC1 = Math.subtractExact(lowestKeeping.keepingSaving(), floorAmount);
        long limitC2 = Math.subtractExact(lowestStopping, floorAmount);
        long limitC3 = lowestStopping;
        JudgmentStatus status = judge(amount, limitC1, limitC2, limitC3);
        long margin = Math.subtractExact(limitC1, amount);

        JudgmentDetail detail = new JudgmentDetail(
                status == JudgmentStatus.SAFE ? margin : null,
                floorAmount,
                balanceSource,
                withPurchase(dailyBalances, amount, purchaseDate),
                new Trough(lowestKeeping.date(), lowestKeeping.keepingSaving(),
                        Math.subtractExact(lowestKeeping.keepingSaving(), amount)),
                List.of(), null, null, null);
        return new JudgmentResult(status, limitC1, limitC2, limitC3,
                Math.max(0, Math.negateExact(margin)), detail);
    }

    private JudgmentStatus judge(long amount, long limitC1, long limitC2, long limitC3) {
        if (amount <= limitC1) {
            return JudgmentStatus.SAFE;
        }
        if (amount <= limitC2) {
            return JudgmentStatus.SAVING_BREACH;
        }
        if (amount <= limitC3) {
            return JudgmentStatus.FLOOR_BREACH;
        }
        return JudgmentStatus.INSUFFICIENT;
    }

    private List<PurchaseDailyBalance> withPurchase(List<DailyBalance> dailyBalances,
            long amount, LocalDate purchaseDate) {
        return dailyBalances.stream()
                .map(balance -> new PurchaseDailyBalance(balance.date(), balance.keepingSaving(),
                        balance.date().isBefore(purchaseDate) ? balance.keepingSaving()
                                : Math.subtractExact(balance.keepingSaving(), amount)))
                .toList();
    }
}
