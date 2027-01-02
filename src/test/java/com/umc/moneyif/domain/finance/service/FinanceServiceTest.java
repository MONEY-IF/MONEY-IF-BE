package com.umc.moneyif.domain.finance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.finance.dto.FinanceProfileResponse;
import com.umc.moneyif.domain.finance.dto.FinanceProfileUpdateRequest;
import com.umc.moneyif.domain.finance.dto.FinanceResponse;
import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import com.umc.moneyif.domain.finance.entity.FixedExpense;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.finance.repository.FinanceProfileRepository;
import com.umc.moneyif.domain.finance.repository.FixedExpenseRepository;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.finance.repository.PlannedExpenseRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import com.umc.moneyif.domain.savings.entity.SavingsRecordSourceType;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.service.SavingsPeriodCalculator;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** 실제 DB에서 조회와 저장을 확인한다. 저장한 데이터는 테스트가 끝나면 롤백한다. */
@SpringBootTest
@Transactional
class FinanceServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);

    @Autowired private MemberRepository memberRepository;
    @Autowired private FinanceProfileRepository financeProfileRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private FixedExpenseRepository fixedExpenseRepository;
    @Autowired private PlannedExpenseRepository plannedExpenseRepository;
    @Autowired private SavingsPlanRepository savingsPlanRepository;
    @Autowired private SavingsPeriodRepository savingsPeriodRepository;
    @Autowired private SavingsRecordRepository savingsRecordRepository;
    @Autowired private SavingsPeriodCalculator savingsPeriodCalculator;
    @Autowired private EntityManager entityManager;

    private FinanceService service;
    private Member member;
    private Member otherMember;

    @BeforeEach
    void setUp() {
        // 한국 시간으로는 11월 12일 0시 30분, UTC로는 아직 11월 11일이다.
        Clock clock = Clock.fixed(Instant.parse("2026-11-11T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new FinanceService(memberRepository, financeProfileRepository, incomeRepository,
                fixedExpenseRepository, plannedExpenseRepository, savingsPlanRepository,
                savingsPeriodRepository, savingsRecordRepository, savingsPeriodCalculator, clock);
        member = Member.createLocal(null, "hash", "모아");
        otherMember = Member.createLocal(null, "hash", "다른모아");
        entityManager.persist(member);
        entityManager.persist(otherMember);
    }

    @Test
    @DisplayName("재정 정보를 입력한 적 없는 회원은 빈 값으로 조회되고 프로필도 만들지 않는다")
    void returnsEmptyForNewMember() {
        FinanceResponse response = get();

        assertEquals(new FinanceProfileResponse(null, null, null, null, 0L), response.profile());
        assertFalse(response.readyToJudge());
        assertEquals(List.of("balance", "dailyLivingCost"), response.missingFields());
        assertTrue(response.incomes().isEmpty());
        assertTrue(response.fixedExpenses().isEmpty());
        assertTrue(response.plannedExpenses().isEmpty());
        assertNull(response.savingPlan());
        assertTrue(financeProfileRepository.findByMember_MemberId(member.getMemberId()).isEmpty());
    }

    @Test
    @DisplayName("본인의 재정 정보만 모두 조회하고, 잔액을 입력한 지 며칠인지 계산한다")
    void returnsOnlyOwnFinance() {
        saveAll(member, 780_000L, 1);
        saveAll(otherMember, 1L, 2);

        FinanceResponse response = get();

        assertEquals(new FinanceProfileResponse(
                780_000L, LocalDate.of(2026, 11, 9), 3, 10_000L, 100_000L), response.profile());
        assertTrue(response.readyToJudge());
        assertTrue(response.missingFields().isEmpty());
        assertEquals(1, response.incomes().size());
        assertEquals("수입1", response.incomes().get(0).name());
        assertNull(response.incomes().get(0).amount());
        assertEquals(10, response.incomes().get(0).dayOfMonth());
        assertTrue(response.incomes().get(0).primary());
        assertEquals(1, response.fixedExpenses().size());
        assertEquals("고정1", response.fixedExpenses().get(0).name());
        assertEquals(50_000L, response.fixedExpenses().get(0).amount());
        assertEquals(1, response.plannedExpenses().size());
        assertEquals("예정1", response.plannedExpenses().get(0).name());
    }

    @Test
    @DisplayName("지난 예정지출은 빼고 오늘부터 날짜가 빠른 순서로 돌려준다")
    void returnsUpcomingPlannedExpensesInOrder() {
        savePlannedExpense(member, "나중", TODAY.plusDays(30));
        savePlannedExpense(member, "어제", TODAY.minusDays(1));
        savePlannedExpense(member, "내일", TODAY.plusDays(1));
        savePlannedExpense(member, "오늘", TODAY);

        assertEquals(List.of("오늘", "내일", "나중"), get().plannedExpenses().stream()
                .map(FinanceResponse.PlannedExpenseItem::name).toList());
    }

    @Test
    @DisplayName("이번 기간의 저축일과 목표에서 기록을 뺀 남은 저축을 돌려준다")
    void returnsRemainingSaving() {
        savePlan(15, false);
        SavingsPeriod period = savePeriod(300_000, false, LocalDate.of(2026, 11, 15));
        saveRecord(period, 100_000);
        saveRecord(period, 80_000);

        assertEquals(new FinanceResponse.SavingPlanItem(
                "노트북", 300_000L, 15, LocalDate.of(2026, 11, 15), 120_000L), get().savingPlan());

        saveRecord(period, 200_000);
        assertEquals(0L, get().savingPlan().remainingAmount());
    }

    @Test
    @DisplayName("저축일 당일에도 이번 기간의 남은 저축을 돌려준다")
    void returnsRemainingSavingOnSavingDay() {
        savePlan(12, false);
        saveRecord(savePeriod(300_000, false, TODAY), 50_000);

        assertEquals(TODAY, get().savingPlan().savingDate());
        assertEquals(250_000L, get().savingPlan().remainingAmount());
    }

    @Test
    @DisplayName("쉬는 기간에는 남은 저축이 0원이다")
    void returnsZeroRemainingWhenResting() {
        savePlan(15, false);
        savePeriod(300_000, true, LocalDate.of(2026, 11, 15));

        assertEquals(0L, get().savingPlan().remainingAmount());
    }

    @Test
    @DisplayName("이번 기간이 아직 없으면 다음 저축일에 목표 전액이 남았다고 본다")
    void returnsFullTargetWithoutCurrentPeriod() {
        savePlan(null, true);

        assertEquals(new FinanceResponse.SavingPlanItem(
                "노트북", 300_000L, null, LocalDate.of(2026, 11, 30), 300_000L), get().savingPlan());
    }

    @Test
    @DisplayName("첫 저장이면 프로필을 만들고, 비운 마지노선은 0원, 입력일은 한국 날짜로 저장한다")
    void createsProfile() {
        FinanceProfileResponse response = update(-5_000L, 10_000L, null);

        assertEquals(new FinanceProfileResponse(-5_000L, TODAY, 0, 10_000L, 0L), response);
        flushAndClear();
        assertEquals(response, get().profile());
    }

    @Test
    @DisplayName("보낸 값만 바꾸고, 잔액을 안 보내면 입력일도 그대로 둔다")
    void updatesOnlySentValues() {
        saveProfile(member, 780_000L);

        update(null, 0L, null);
        flushAndClear();
        assertEquals(new FinanceProfileResponse(
                780_000L, LocalDate.of(2026, 11, 9), 3, 0L, 100_000L), get().profile());

        update(null, null, 0L);
        flushAndClear();
        assertEquals(new FinanceProfileResponse(
                780_000L, LocalDate.of(2026, 11, 9), 3, 0L, 0L), get().profile());
    }

    @Test
    @DisplayName("같은 잔액을 보내도 입력일이 오늘로 바뀐다")
    void confirmsSameBalance() {
        saveProfile(member, 780_000L);

        update(780_000L, null, null);
        flushAndClear();

        assertEquals(new FinanceProfileResponse(
                780_000L, TODAY, 0, 10_000L, 100_000L), get().profile());
    }

    @Test
    @DisplayName("없는 회원이면 조회와 저장 모두 401 오류를 던진다")
    void rejectsUnknownMember() {
        var request = new FinanceProfileUpdateRequest(1L, null, null);
        for (Long memberId : new Long[] {null, Long.MAX_VALUE}) {
            assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, assertThrows(BaseException.class,
                    () -> service.get(memberId)).getBaseResponseCode());
            assertEquals(ErrorResponseCode.UNAUTHORIZED_REQUEST, assertThrows(BaseException.class,
                    () -> service.updateProfile(memberId, request)).getBaseResponseCode());
        }
    }

    private FinanceResponse get() {
        return service.get(member.getMemberId());
    }

    private FinanceProfileResponse update(Long balance, Long dailyLivingCost, Long floorAmount) {
        return service.updateProfile(member.getMemberId(),
                new FinanceProfileUpdateRequest(balance, dailyLivingCost, floorAmount));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private void saveAll(Member owner, long balance, int number) {
        saveProfile(owner, balance);
        incomeRepository.save(Income.builder().member(owner).name("수입" + number)
                .dayOfMonth(10).primary(true).build());
        fixedExpenseRepository.save(FixedExpense.builder().member(owner).name("고정" + number)
                .amount(50_000L).dayOfMonth(25).build());
        savePlannedExpense(owner, "예정" + number, TODAY.plusDays(number));
    }

    private void saveProfile(Member owner, long balance) {
        financeProfileRepository.save(FinanceProfile.builder().member(owner).balance(balance)
                .balanceEnteredOn(LocalDate.of(2026, 11, 9)).dailyLivingCost(10_000L)
                .floorAmount(100_000L).build());
    }

    private void savePlannedExpense(Member owner, String name, LocalDate plannedDate) {
        plannedExpenseRepository.save(PlannedExpense.builder().member(owner).name(name)
                .amount(30_000L).plannedDate(plannedDate).build());
    }

    private void savePlan(Integer savingDay, boolean monthEnd) {
        savingsPlanRepository.save(SavingsPlan.builder().member(member).monthlyAmount(300_000L)
                .savingDay(savingDay).monthEnd(monthEnd).purposeName("노트북").build());
    }

    private SavingsPeriod savePeriod(long target, boolean rest, LocalDate endDate) {
        return savingsPeriodRepository.save(SavingsPeriod.builder().member(member)
                .baseAmount(target).targetAmount(target).rest(rest)
                .periodStartDate(endDate.minusMonths(1).plusDays(1)).periodEndDate(endDate).build());
    }

    private void saveRecord(SavingsPeriod period, long amount) {
        savingsRecordRepository.save(SavingsRecord.builder().savingsPeriod(period).amount(amount)
                .savedOn(TODAY).sourceType(SavingsRecordSourceType.MANUAL).build());
    }
}
