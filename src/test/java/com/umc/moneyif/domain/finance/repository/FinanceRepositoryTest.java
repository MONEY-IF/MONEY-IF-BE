package com.umc.moneyif.domain.finance.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import com.umc.moneyif.domain.finance.entity.FixedExpense;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.member.entity.Member;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.annotation.Transactional;

/** 실제 DB에서 매핑과 제약을 확인한다. 저장한 데이터는 테스트가 끝나면 롤백한다. */
@SpringBootTest
@Transactional
class FinanceRepositoryTest {

    private static final LocalDate DATE = LocalDate.of(2027, 1, 1);

    @Autowired private FinanceProfileRepository financeProfileRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private FixedExpenseRepository fixedExpenseRepository;
    @Autowired private PlannedExpenseRepository plannedExpenseRepository;
    @Autowired private EntityManager entityManager;

    private Member member;
    private Member otherMember;

    @BeforeEach
    void setUp() {
        member = Member.createLocal(null, "hash", "모아");
        otherMember = Member.createLocal(null, "hash", "다른모아");
        entityManager.persist(member);
        entityManager.persist(otherMember);
        entityManager.flush();
    }

    @Test
    @DisplayName("재정 프로필을 저장하고 회원으로 조회한다")
    void savesProfile() {
        financeProfileRepository.saveAndFlush(profile(-5000L, DATE, 10000L, 100000L));
        entityManager.clear();

        FinanceProfile saved = financeProfileRepository
                .findByMember_MemberId(member.getMemberId()).orElseThrow();

        assertEquals(-5000L, saved.getBalance());
        assertEquals(DATE, saved.getBalanceEnteredOn());
        assertEquals(10000L, saved.getDailyLivingCost());
        assertEquals(100000L, saved.getFloorAmount());
        assertNotNull(saved.getCreatedAt());
        assertNotNull(saved.getUpdatedAt());
        assertTrue(financeProfileRepository
                .findByMember_MemberId(otherMember.getMemberId()).isEmpty());
    }

    @Test
    @DisplayName("값을 비운 프로필은 마지노선만 0원으로 저장한다")
    void savesEmptyProfileWithZeroFloor() {
        financeProfileRepository.saveAndFlush(profile(null, null, null, null));
        entityManager.clear();

        FinanceProfile saved = financeProfileRepository
                .findByMember_MemberId(member.getMemberId()).orElseThrow();

        assertNull(saved.getBalance());
        assertNull(saved.getBalanceEnteredOn());
        assertNull(saved.getDailyLivingCost());
        assertEquals(0L, saved.getFloorAmount());
    }

    @Test
    @DisplayName("회원당 재정 프로필은 1개만 저장된다")
    void rejectsSecondProfile() {
        financeProfileRepository.saveAndFlush(profile(1000L, DATE, 0L, 0L));

        assertRejected("uk_finance_profile_member",
                () -> financeProfileRepository.saveAndFlush(profile(2000L, DATE, 0L, 0L)));
    }

    @Test
    @DisplayName("잔액과 입력일 중 하나만 있으면 거부한다")
    void rejectsBalanceWithoutDate() {
        assertRejected("ck_finance_profile_balance_date",
                () -> financeProfileRepository.saveAndFlush(profile(1000L, null, 0L, 0L)));
    }

    @Test
    @DisplayName("입력일만 있고 잔액이 없어도 거부한다")
    void rejectsDateWithoutBalance() {
        assertRejected("ck_finance_profile_balance_date",
                () -> financeProfileRepository.saveAndFlush(profile(null, DATE, 0L, 0L)));
    }

    @Test
    @DisplayName("음수 생활비를 거부한다")
    void rejectsNegativeLivingCost() {
        assertRejected("ck_finance_profile_living_cost",
                () -> financeProfileRepository.saveAndFlush(profile(1000L, DATE, -1L, 0L)));
    }

    @Test
    @DisplayName("음수 마지노선을 거부한다")
    void rejectsNegativeFloor() {
        assertRejected("ck_finance_profile_floor",
                () -> financeProfileRepository.saveAndFlush(profile(1000L, DATE, 0L, -1L)));
    }

    @Test
    @DisplayName("들어오는 돈은 금액 없이도 저장되고 본인 것만 조회된다")
    void savesIncomes() {
        incomeRepository.save(income(member, null, 31, true));
        incomeRepository.save(income(member, 700000L, 10, false));
        incomeRepository.save(income(otherMember, 1L, 1, false));
        entityManager.flush();
        entityManager.clear();

        List<Income> saved = incomeRepository.findAllByMember_MemberId(member.getMemberId());

        assertEquals(2, saved.size());
        Income primary = saved.stream().filter(Income::isPrimary).findFirst().orElseThrow();
        assertNull(primary.getAmount());
        assertEquals(31, primary.getDayOfMonth());
    }

    @Test
    @DisplayName("0원 수입을 거부한다")
    void rejectsZeroIncome() {
        assertRejected("ck_income_amount",
                () -> incomeRepository.saveAndFlush(income(member, 0L, 10, false)));
    }

    @Test
    @DisplayName("32일 수입을 거부한다")
    void rejectsInvalidIncomeDay() {
        assertRejected("ck_income_day",
                () -> incomeRepository.saveAndFlush(income(member, 1L, 32, false)));
    }

    @Test
    @DisplayName("고정지출을 저장하고 본인 것만 조회한다")
    void savesFixedExpenses() {
        fixedExpenseRepository.save(fixedExpense(member, 50000L, 25));
        fixedExpenseRepository.save(fixedExpense(otherMember, 1L, 1));
        entityManager.flush();
        entityManager.clear();

        List<FixedExpense> saved =
                fixedExpenseRepository.findAllByMember_MemberId(member.getMemberId());

        assertEquals(1, saved.size());
        assertEquals("월세", saved.get(0).getName());
        assertEquals(50000L, saved.get(0).getAmount());
        assertEquals(25, saved.get(0).getDayOfMonth());
    }

    @Test
    @DisplayName("0원 고정지출을 거부한다")
    void rejectsZeroFixedExpense() {
        assertRejected("ck_fixed_expense_amount",
                () -> fixedExpenseRepository.saveAndFlush(fixedExpense(member, 0L, 25)));
    }

    @Test
    @DisplayName("0일 고정지출을 거부한다")
    void rejectsInvalidFixedExpenseDay() {
        assertRejected("ck_fixed_expense_day",
                () -> fixedExpenseRepository.saveAndFlush(fixedExpense(member, 1L, 0)));
    }

    @Test
    @DisplayName("예정지출을 저장하고 본인 것만 조회한다")
    void savesPlannedExpenses() {
        plannedExpenseRepository.save(plannedExpense(member, 50000L));
        plannedExpenseRepository.save(plannedExpense(otherMember, 1L));
        entityManager.flush();
        entityManager.clear();

        List<PlannedExpense> saved =
                plannedExpenseRepository.findAllByMember_MemberId(member.getMemberId());

        assertEquals(1, saved.size());
        assertNull(saved.get(0).getName());
        assertEquals(50000L, saved.get(0).getAmount());
        assertEquals(DATE, saved.get(0).getPlannedDate());
    }

    @Test
    @DisplayName("0원 예정지출을 거부한다")
    void rejectsZeroPlannedExpense() {
        assertRejected("ck_planned_expense_amount",
                () -> plannedExpenseRepository.saveAndFlush(plannedExpense(member, 0L)));
    }

    /** 다른 이유의 실패를 통과로 보지 않도록 어떤 제약에 걸렸는지까지 확인한다. */
    private void assertRejected(String constraint, Executable executable) {
        DataAccessException exception = assertThrows(DataAccessException.class, executable);
        String message = NestedExceptionUtils.getMostSpecificCause(exception).getMessage();
        assertTrue(message.contains(constraint), message);
    }

    private FinanceProfile profile(Long balance, LocalDate enteredOn, Long livingCost, Long floor) {
        return FinanceProfile.builder()
                .member(member)
                .balance(balance)
                .balanceEnteredOn(enteredOn)
                .dailyLivingCost(livingCost)
                .floorAmount(floor)
                .build();
    }

    private Income income(Member owner, Long amount, int day, boolean primary) {
        return Income.builder()
                .member(owner).amount(amount).dayOfMonth(day).primary(primary).build();
    }

    private FixedExpense fixedExpense(Member owner, Long amount, int day) {
        return FixedExpense.builder()
                .member(owner).name("월세").amount(amount).dayOfMonth(day).build();
    }

    private PlannedExpense plannedExpense(Member owner, Long amount) {
        return PlannedExpense.builder()
                .member(owner).amount(amount).plannedDate(DATE).build();
    }
}
