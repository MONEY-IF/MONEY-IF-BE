package com.umc.moneyif.domain.judgment.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.finance.exception.FinanceErrorCode;
import com.umc.moneyif.domain.finance.repository.FinanceProfileRepository;
import com.umc.moneyif.domain.finance.repository.FixedExpenseRepository;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.finance.repository.PlannedExpenseRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import com.umc.moneyif.domain.savings.entity.SavingsRecordSourceType;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.global.exception.BaseException;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** 실제 DB의 재정·저축 정보로 계산되는지 확인한다. 저장한 데이터는 테스트가 끝나면 롤백한다. */
@SpringBootTest
@Transactional
class DailyBalanceServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);

    @Autowired private FinanceProfileRepository financeProfileRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private FixedExpenseRepository fixedExpenseRepository;
    @Autowired private PlannedExpenseRepository plannedExpenseRepository;
    @Autowired private SavingsPlanRepository savingsPlanRepository;
    @Autowired private SavingsPeriodRepository savingsPeriodRepository;
    @Autowired private SavingsRecordRepository savingsRecordRepository;
    @Autowired private SavingsTransferScheduler transferScheduler;
    @Autowired private DailyBalanceCalculator calculator;
    @Autowired private EntityManager entityManager;

    private DailyBalanceService service;
    private Member member;
    private Member otherMember;

    @BeforeEach
    void setUp() {
        // 한국 시간으로는 11월 12일 0시 30분, UTC로는 아직 11월 11일이다.
        Clock clock = Clock.fixed(Instant.parse("2026-11-11T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new DailyBalanceService(financeProfileRepository, incomeRepository,
                fixedExpenseRepository, plannedExpenseRepository, savingsPlanRepository,
                savingsPeriodRepository, savingsRecordRepository, transferScheduler,
                calculator, clock);
        member = Member.createLocal(null, "hash", "모아");
        otherMember = Member.createLocal(null, "hash", "다른모아");
        entityManager.persist(member);
        entityManager.persist(otherMember);
    }

    @Test
    @DisplayName("와이어프레임 예시에서 가장 낮은 날은 12월 9일이다")
    void matchesWireframeExample() {
        saveProfile(member, 690_000L, 10_000L);
        saveIncome(member, 700_000L, 10);
        savePlannedExpense(member, 50_000, LocalDate.of(2026, 12, 20));
        savePlan(member);
        SavingsPeriod period = savePeriod(member);
        saveRecord(period, 100_000);
        saveRecord(period, 80_000);
        // 다른 회원의 정보는 계산에 섞이지 않아야 한다.
        saveProfile(otherMember, 1L, 1L);
        saveIncome(otherMember, 9_000_000L, 13);
        savePlannedExpense(otherMember, 9_000_000, TODAY.plusDays(2));
        savePlan(otherMember);
        saveRecord(savePeriod(otherMember), 300_000);

        List<DailyBalance> result = calculate(TODAY);

        assertEquals(new DailyBalance(TODAY, 690_000, 690_000), result.get(0));
        assertEquals(LocalDate.of(2027, 2, 12), result.get(result.size() - 1).date());
        assertEquals(new DailyBalance(LocalDate.of(2026, 12, 9), 420_000, 300_000),
                result.stream().min(Comparator.comparingLong(DailyBalance::keepingSaving))
                        .orElseThrow());
        assertEquals(420_000,
                result.stream().mapToLong(DailyBalance::stoppingSaving).min().orElseThrow());
    }

    @Test
    @DisplayName("저축 목표가 없으면 두 잔액이 같다")
    void calculatesWithoutSavingsPlan() {
        saveProfile(member, 690_000L, 10_000L);

        List<DailyBalance> result = calculate(TODAY);

        assertEquals(93, result.size());
        assertTrue(result.stream().allMatch(b -> b.stoppingSaving() == b.keepingSaving()));
    }

    @Test
    @DisplayName("오늘이 속한 기간이 없으면 다음 저축일에 목표 전액이 빠진다")
    void calculatesWithoutCurrentPeriod() {
        saveProfile(member, 690_000L, 0L);
        savePlan(member);

        List<DailyBalance> result = calculate(TODAY);

        assertEquals(690_000, result.get(2).keepingSaving());
        assertEquals(new DailyBalance(LocalDate.of(2026, 11, 15), 690_000, 390_000),
                result.get(3));
    }

    @Test
    @DisplayName("구매일 뒤 3개월까지, 12개월이 넘으면 12개월까지만 계산한다")
    void extendsToThreeMonthsAfterPurchase() {
        saveProfile(member, 0L, 0L);

        assertEquals(LocalDate.of(2027, 2, 12), lastDate(TODAY));
        assertEquals(LocalDate.of(2027, 2, 13), lastDate(TODAY.plusDays(1)));
        assertEquals(LocalDate.of(2027, 8, 1), lastDate(LocalDate.of(2027, 5, 1)));
        assertEquals(LocalDate.of(2027, 11, 12), lastDate(LocalDate.of(2027, 9, 1)));
    }

    @Test
    @DisplayName("예정지출이 더 멀면 그날까지, 12개월이 넘으면 12개월까지만 계산한다")
    void extendsToPlannedExpenseUpToTwelveMonths() {
        saveProfile(member, 0L, 0L);
        savePlannedExpense(member, 1_000, LocalDate.of(2027, 6, 1));
        assertEquals(LocalDate.of(2027, 6, 1), lastDate(TODAY));

        savePlannedExpense(member, 1_000, LocalDate.of(2027, 11, 13));
        assertEquals(LocalDate.of(2027, 11, 12), lastDate(TODAY));
    }

    @Test
    @DisplayName("재정 프로필, 잔액, 하루 생활비 중 하나라도 없으면 오류를 던진다")
    void requiresBalanceAndLivingCost() {
        assertProfileRequired(member);

        saveProfile(member, null, 10_000L);
        assertProfileRequired(member);

        saveProfile(otherMember, 690_000L, null);
        assertProfileRequired(otherMember);
    }

    private void assertProfileRequired(Member owner) {
        entityManager.flush();
        BaseException exception = assertThrows(BaseException.class,
                () -> service.calculate(owner.getMemberId(), TODAY));
        assertEquals(FinanceErrorCode.PROFILE_REQUIRED, exception.getBaseResponseCode());
    }

    private LocalDate lastDate(LocalDate purchaseDate) {
        List<DailyBalance> result = calculate(purchaseDate);
        return result.get(result.size() - 1).date();
    }

    private List<DailyBalance> calculate(LocalDate purchaseDate) {
        entityManager.flush();
        entityManager.clear();
        return service.calculate(member.getMemberId(), purchaseDate);
    }

    private void saveProfile(Member owner, Long balance, Long livingCost) {
        entityManager.persist(FinanceProfile.builder().member(owner).balance(balance)
                .balanceEnteredOn(balance == null ? null : TODAY)
                .dailyLivingCost(livingCost).floorAmount(100_000L).build());
    }

    private void saveIncome(Member owner, Long amount, int day) {
        entityManager.persist(Income.builder().member(owner).amount(amount).dayOfMonth(day).build());
    }

    private void savePlannedExpense(Member owner, long amount, LocalDate date) {
        entityManager.persist(PlannedExpense.builder()
                .member(owner).amount(amount).plannedDate(date).build());
    }

    private void savePlan(Member owner) {
        entityManager.persist(SavingsPlan.builder()
                .member(owner).monthlyAmount(300_000L).savingDay(15).build());
    }

    private SavingsPeriod savePeriod(Member owner) {
        SavingsPeriod period = SavingsPeriod.builder().member(owner)
                .baseAmount(300_000L).targetAmount(300_000L).rest(false)
                .periodStartDate(LocalDate.of(2026, 10, 16))
                .periodEndDate(LocalDate.of(2026, 11, 15)).build();
        entityManager.persist(period);
        return period;
    }

    private void saveRecord(SavingsPeriod period, long amount) {
        entityManager.persist(SavingsRecord.builder().savingsPeriod(period).amount(amount)
                .savedOn(TODAY).sourceType(SavingsRecordSourceType.MANUAL).build());
    }
}
