package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.domain.moa.entity.MoaStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 판정 상세. JSON으로 저장되므로 필드 이름을 바꾸면 이미 저장된 판정을 읽지 못할 수 있다.
 * 금액은 원 단위이고, 지킴률은 소수 둘째 자리까지 남기고 그 아래를 버린 % 값이다.
 *
 * @param margin        여유 금액(C1 − 소비 금액). 안전이 아니면 null
 * @param floorAmount   계산에 쓴 마지노선
 * @param balanceSource 계산에 쓴 통장 잔액
 * @param dailyBalances 오늘부터 분석 기간 끝까지의 날짜별 잔액. 날짜순
 * @param trough        소비일 이후 저축을 지킬 때 잔액이 가장 낮은 날
 * @param savingCuts    줄여야 하는 저축. 이른 저축일부터 담고, 없으면 빈 목록
 * @param goalImpact    모으는 목표의 지연. 목표가 없거나 계산할 수 없으면 null
 * @param moaPreview    모아 상태 예고. 저축 목표가 없으면 null
 * @param alternatives  대안. 안전이면 null
 */
public record JudgmentDetail(
    Long margin,
    long floorAmount,
    BalanceSource balanceSource,
    List<PurchaseDailyBalance> dailyBalances,
    Trough trough,
    List<SavingCut> savingCuts,
    GoalImpact goalImpact,
    MoaPreview moaPreview,
    Alternatives alternatives
) {

    /** 직접 입력한 잔액과, 그 잔액을 입력하거나 맞다고 확인한 날. */
    public record BalanceSource(long balance, LocalDate enteredOn) {
    }

    /** 저축을 계획대로 할 때, 소비하지 않은 경우와 소비한 경우의 하루 마감 잔액. */
    public record PurchaseDailyBalance(LocalDate date, long withoutPurchase, long withPurchase) {
    }

    /** 가장 낮은 날과 그날의 하루 마감 잔액. */
    public record Trough(LocalDate date, long withoutPurchase, long withPurchase) {
    }

    /**
     * 저축 기간 하나에서 줄어드는 저축.
     *
     * @param savingDate              돈이 빠지는 저축일(기간의 마감일)
     * @param targetAmount            그 기간의 저축 목표
     * @param expectedAmount          줄인 뒤 그 기간의 예상 저축액. 이미 기록한 금액을 포함한다.
     * @param cutAmount               줄여야 하는 금액
     * @param expectedAchievementRate 줄인 뒤의 예상 지킴률
     */
    public record SavingCut(
        LocalDate savingDate,
        long targetAmount,
        long expectedAmount,
        long cutAmount,
        BigDecimal expectedAchievementRate
    ) {
    }

    /** 모으는 목표의 원래 달성일과 소비한 뒤의 달성일. */
    public record GoalImpact(String goalName, LocalDate originalDate, LocalDate delayedDate) {
    }

    /**
     * 저축 기간 하나의 모아 상태 예고. 실제 상태는 정산에서만 바뀐다.
     * 저축이 줄어드는 가장 이른 기간을 예고하고, 줄어드는 기간이 없으면 이번 기간을 예고한다.
     * 쉬는 기간은 정산하지 않으므로 예상 상태가 지금 상태와 같고 예상 지킴률은 null이다.
     *
     * @param savingDate              예고하는 기간의 저축일(마감일)
     * @param currentStatus           지금 모아 상태
     * @param expectedStatus          그 기간을 정산한 뒤의 예상 상태
     * @param expectedAchievementRate 그 기간의 예상 지킴률. 쉬는 기간이면 null
     */
    public record MoaPreview(
        LocalDate savingDate,
        MoaStatus currentStatus,
        MoaStatus expectedStatus,
        BigDecimal expectedAchievementRate
    ) {
    }

    /**
     * 판정 화면에 보여줄 대안. C3은 권하지 않으므로 담지 않는다.
     *
     * @param amountAdjustment 금액 조정
     * @param postponement     미루기
     * @param savingAdjustment 저축 조정. 저축 침범이 아니면 null
     */
    public record Alternatives(
        AmountAdjustment amountAdjustment,
        Postponement postponement,
        SavingAdjustment savingAdjustment
    ) {
    }

    /**
     * @param keepingSaving  저축을 지키는 금액(C1). 기본으로 권한다.
     * @param stoppingSaving 저축을 멈출 때의 금액(C2). 보조로 권한다. 저축 침범이거나 저축 목표가 없으면 null
     */
    public record AmountAdjustment(AmountOption keepingSaving, AmountOption stoppingSaving) {
    }

    /**
     * @param maxAmount 쓸 수 있는 최대 금액. 한도를 그대로 담아 음수일 수 있고, 0 이하면 권할 수 없다.
     * @param effect    maxAmount만큼 쓸 때의 결과. maxAmount가 0 이하면 null
     */
    public record AmountOption(long maxAmount, Effect effect) {
    }

    /**
     * @param earliestDate 저축을 지키며 살 수 있는 가장 빠른 날. 12개월 안에 없으면 null
     * @param effect       그날로 미룰 때의 결과. earliestDate가 null이면 null
     */
    public record Postponement(LocalDate earliestDate, Effect effect) {
    }

    /** 저축을 cutAmount만큼 줄이고 그대로 사는 방법. */
    public record SavingAdjustment(long cutAmount, Effect effect) {
    }

    /**
     * 대안을 적용한 뒤의 비교값. 저축과 모아 상태는 {@link MoaPreview#savingDate()}와 같은 기간의 값이다.
     *
     * @param expectedSavingAmount 그 기간의 예상 저축액. 이미 기록한 금액을 포함한다. 저축 목표가 없으면 null
     * @param goalDate             모으는 목표의 달성일. 목표가 없거나 계산할 수 없으면 null
     * @param expectedMoaStatus    그 기간을 정산한 뒤의 예상 모아 상태. 저축 목표가 없으면 null
     */
    public record Effect(
        Long expectedSavingAmount,
        LocalDate goalDate,
        MoaStatus expectedMoaStatus
    ) {
    }
}
