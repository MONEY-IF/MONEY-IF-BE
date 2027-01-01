package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.Alternatives;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.AmountAdjustment;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.AmountOption;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.BalanceSource;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.Effect;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.MoaPreview;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.Postponement;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.PurchaseDailyBalance;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.SavingAdjustment;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.SavingCut;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.Trough;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 엔진 계산이 완성되기 전에 테스트에서 쓰는 예시 결과.
 * 와이어프레임 예시(2026-11-12, 잔액 69만 원)의 숫자이며, 날짜별 잔액은 3일만 담았다.
 */
public final class JudgmentResultFixture {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);
    private static final LocalDate SAVING_DATE = LocalDate.of(2026, 11, 15);
    private static final LocalDate TROUGH_DATE = LocalDate.of(2026, 12, 9);

    private JudgmentResultFixture() {
    }

    /** 오늘 15만 원을 쓰는 안전 판정. */
    public static JudgmentResult safe() {
        return new JudgmentResult(JudgmentStatus.SAFE, 200_000, 320_000, 420_000, 0,
                new JudgmentDetail(50_000L, 100_000, balanceSource(), dailyBalances(150_000),
                        new Trough(TROUGH_DATE, 300_000, 150_000), List.of(), null,
                        new MoaPreview(SAVING_DATE, MoaStatus.HEALTHY, MoaStatus.HEALTHY,
                                new BigDecimal("100.00")), null));
    }

    /** 오늘 30만 원을 쓰는 저축 침범 판정. */
    public static JudgmentResult savingBreach() {
        Effect savingKept = new Effect(300_000L, null, MoaStatus.HEALTHY);
        Effect savingReduced = new Effect(200_000L, null, MoaStatus.HEALTHY);
        return new JudgmentResult(JudgmentStatus.SAVING_BREACH, 200_000, 320_000, 420_000, 100_000,
                new JudgmentDetail(null, 100_000, balanceSource(), dailyBalances(300_000),
                        new Trough(TROUGH_DATE, 300_000, 0),
                        List.of(new SavingCut(SAVING_DATE,
                                300_000, 200_000, 100_000, new BigDecimal("66.66"))),
                        null,
                        new MoaPreview(SAVING_DATE, MoaStatus.HEALTHY, MoaStatus.HEALTHY,
                                new BigDecimal("66.66")),
                        new Alternatives(
                                new AmountAdjustment(new AmountOption(200_000, savingKept), null),
                                new Postponement(LocalDate.of(2027, 1, 10), savingKept),
                                new SavingAdjustment(100_000, savingReduced))));
    }

    /**
     * 오늘 40만 원을 쓰는 마지노선 침범 판정.
     * 줄여야 하는 저축은 이번 기간만 담았다. 남은 금액을 다음 기간에 나누는 방법은 대가 계산에서 정한다.
     */
    public static JudgmentResult floorBreach() {
        Effect savingKept = new Effect(300_000L, null, MoaStatus.HEALTHY);
        Effect savingStopped = new Effect(180_000L, null, MoaStatus.HEALTHY);
        return new JudgmentResult(JudgmentStatus.FLOOR_BREACH, 200_000, 320_000, 420_000, 200_000,
                new JudgmentDetail(null, 100_000, balanceSource(), dailyBalances(400_000),
                        new Trough(TROUGH_DATE, 300_000, -100_000),
                        List.of(new SavingCut(SAVING_DATE,
                                300_000, 180_000, 120_000, new BigDecimal("60.00"))),
                        null,
                        new MoaPreview(SAVING_DATE, MoaStatus.HEALTHY, MoaStatus.HEALTHY,
                                new BigDecimal("60.00")),
                        new Alternatives(
                                new AmountAdjustment(
                                        new AmountOption(200_000, savingKept),
                                        new AmountOption(320_000, savingStopped)),
                                new Postponement(LocalDate.of(2027, 2, 10), savingKept),
                                null)));
    }

    private static BalanceSource balanceSource() {
        return new BalanceSource(690_000, TODAY);
    }

    private static List<PurchaseDailyBalance> dailyBalances(long amount) {
        return List.of(
                new PurchaseDailyBalance(TODAY, 690_000, 690_000 - amount),
                new PurchaseDailyBalance(TROUGH_DATE, 300_000, 300_000 - amount),
                new PurchaseDailyBalance(LocalDate.of(2026, 12, 10), 990_000, 990_000 - amount));
    }
}
