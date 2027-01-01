package com.umc.moneyif.domain.judgment.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.finance.exception.FinanceErrorCode;
import com.umc.moneyif.domain.finance.repository.FinanceProfileRepository;
import com.umc.moneyif.domain.finance.repository.FixedExpenseRepository;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.finance.repository.PlannedExpenseRepository;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.BalanceSource;
import com.umc.moneyif.domain.judgment.engine.JudgmentDetail.Trough;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import com.umc.moneyif.domain.savings.entity.SavingsRecordSourceType;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.BaseResponseCode;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** 와이어프레임 예시를 실제 DB에 넣고 판정 결과를 확인한다. 데이터는 테스트가 끝나면 롤백한다. */
@SpringBootTest
@Transactional
class JudgmentEngineServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);

    @Autowired private FinanceProfileRepository financeProfileRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private FixedExpenseRepository fixedExpenseRepository;
    @Autowired private PlannedExpenseRepository plannedExpenseRepository;
    @Autowired private SavingsPlanRepository savingsPlanRepository;
    @Autowired private SavingsPeriodRepository savingsPeriodRepository;
    @Autowired private SavingsRecordRepository savingsRecordRepository;
    @Autowired private SavingsTransferScheduler transferScheduler;
    @Autowired private DailyBalanceCalculator dailyBalanceCalculator;
    @Autowired private JudgmentCalculator judgmentCalculator;
    @Autowired private JudgmentEngine injectedEngine;
    @Autowired private EntityManager entityManager;

    private JudgmentEngine engine;
    private Member member;

    @BeforeEach
    void setUp() {
        // 한국 시간으로는 11월 12일 0시 30분, UTC로는 아직 11월 11일이다.
        Clock clock = Clock.fixed(Instant.parse("2026-11-11T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        DailyBalanceService dailyBalanceService = new DailyBalanceService(financeProfileRepository,
                incomeRepository, fixedExpenseRepository, plannedExpenseRepository,
                savingsPlanRepository, savingsPeriodRepository, savingsRecordRepository,
                transferScheduler, dailyBalanceCalculator, clock);
        engine = new JudgmentEngineService(dailyBalanceService, financeProfileRepository,
                judgmentCalculator, clock);
        member = Member.createLocal(null, "hash", "모아");
        entityManager.persist(member);
    }

    @ParameterizedTest
    @DisplayName("와이어프레임 예시의 네 금액이 차례로 네 상태가 된다")
    @CsvSource({"150000, SAFE, 0", "300000, SAVING_BREACH, 100000",
            "400000, FLOOR_BREACH, 200000", "600000, INSUFFICIENT, 400000"})
    void matchesWireframeExample(long amount, JudgmentStatus status, long adjustment) {
        saveFinance();
        saveSavings();

        JudgmentResult result = judge(amount, TODAY);

        assertEquals(status, result.status());
        assertEquals(200_000, result.limitC1());
        assertEquals(320_000, result.limitC2());
        assertEquals(420_000, result.limitC3());
        assertEquals(adjustment, result.requiredAdjustment());
        assertEquals(100_000, result.detail().floorAmount());
        assertEquals(new BalanceSource(690_000, TODAY), result.detail().balanceSource());
        assertEquals(new Trough(LocalDate.of(2026, 12, 9), 300_000, 300_000 - amount),
                result.detail().trough());
        assertEquals(status == JudgmentStatus.SAFE ? 50_000L : null, result.detail().margin());
    }

    @Test
    @DisplayName("먼 월급날에 사도 그 뒤 잔액이 낮아지는 날까지 본다")
    void looksAfterFarPurchaseDate() {
        saveFinance();
        saveSavings();

        JudgmentResult result = judge(1_000_000, LocalDate.of(2027, 5, 10));

        assertEquals(730_000, result.limitC1());
        assertEquals(JudgmentStatus.SAVING_BREACH, result.status());
        assertEquals(270_000, result.requiredAdjustment());
        assertEquals(LocalDate.of(2027, 6, 9), result.detail().trough().date());
    }

    @Test
    @DisplayName("저축 목표가 없으면 C1과 C2가 같다")
    void hasSameLimitsWithoutSavings() {
        saveFinance();

        JudgmentResult result = judge(320_001, TODAY);

        assertEquals(result.limitC2(), result.limitC1());
        assertEquals(JudgmentStatus.FLOOR_BREACH, result.status());
    }

    @Test
    @DisplayName("구매일은 오늘부터 12개월 되는 날까지만 받는다")
    void limitsPurchaseDateRange() {
        saveFinance();

        assertEquals(LocalDate.of(2027, 11, 12),
                judge(1, LocalDate.of(2027, 11, 12)).detail().trough().date());
        assertError(JudgmentEngineErrorCode.PURCHASE_DATE_TOO_FAR, 1, LocalDate.of(2027, 11, 13));
        assertError(JudgmentEngineErrorCode.PURCHASE_DATE_PAST, 1, TODAY.minusDays(1));
    }

    @Test
    @DisplayName("0원 이하 금액과 재정 정보가 없는 회원은 계산하지 않는다")
    void rejectsInvalidAmountAndMissingProfile() {
        assertError(FinanceErrorCode.INVALID_AMOUNT, 0, TODAY);
        assertError(FinanceErrorCode.INVALID_AMOUNT, -1, TODAY);
        assertError(FinanceErrorCode.PROFILE_REQUIRED, 1, TODAY);
    }

    @Test
    @DisplayName("소비 금액은 10억 원까지만 받는다")
    void limitsAmount() {
        saveFinance();

        assertEquals(JudgmentStatus.INSUFFICIENT, judge(1_000_000_000L, TODAY).status());
        assertError(FinanceErrorCode.INVALID_AMOUNT, 1_000_000_001L, TODAY);
        assertError(FinanceErrorCode.INVALID_AMOUNT, Long.MAX_VALUE, TODAY);
    }

    @Test
    @DisplayName("JudgmentEngine을 주입받으면 실제 계산이 연결된다")
    void injectsRealEngine() {
        assertInstanceOf(JudgmentEngineService.class, injectedEngine);
    }

    private void assertError(BaseResponseCode code, long amount, LocalDate purchaseDate) {
        BaseException exception = assertThrows(BaseException.class,
                () -> judge(amount, purchaseDate));
        assertEquals(code, exception.getBaseResponseCode());
    }

    private JudgmentResult judge(long amount, LocalDate purchaseDate) {
        entityManager.flush();
        entityManager.clear();
        return engine.judge(member.getMemberId(), amount, purchaseDate);
    }

    private void saveFinance() {
        entityManager.persist(FinanceProfile.builder().member(member).balance(690_000L)
                .balanceEnteredOn(TODAY).dailyLivingCost(10_000L).floorAmount(100_000L).build());
        entityManager.persist(Income.builder().member(member).amount(700_000L).dayOfMonth(10).build());
        entityManager.persist(PlannedExpense.builder().member(member).amount(50_000L)
                .plannedDate(LocalDate.of(2026, 12, 20)).build());
    }

    private void saveSavings() {
        entityManager.persist(SavingsPlan.builder()
                .member(member).monthlyAmount(300_000L).savingDay(15).build());
        SavingsPeriod period = SavingsPeriod.builder().member(member)
                .baseAmount(300_000L).targetAmount(300_000L).rest(false)
                .periodStartDate(LocalDate.of(2026, 10, 16))
                .periodEndDate(LocalDate.of(2026, 11, 15)).build();
        entityManager.persist(period);
        entityManager.persist(SavingsRecord.builder().savingsPeriod(period).amount(180_000L)
                .savedOn(TODAY).sourceType(SavingsRecordSourceType.MANUAL).build());
    }
}
