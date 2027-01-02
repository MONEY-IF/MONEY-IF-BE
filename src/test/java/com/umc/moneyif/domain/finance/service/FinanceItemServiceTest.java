package com.umc.moneyif.domain.finance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.umc.moneyif.domain.finance.dto.MonthlyItemCreateRequest;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseCreateRequest;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseUpdateRequest;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.finance.exception.FinanceErrorCode;
import com.umc.moneyif.domain.finance.repository.FixedExpenseRepository;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.finance.repository.PlannedExpenseRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.BaseResponseCode;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

/** 시각을 고정해야 하는 규칙을 실제 DB에서 확인한다. 저장한 데이터는 롤백한다. */
@SpringBootTest
@Transactional
class FinanceItemServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 12);

    @Autowired private MemberRepository memberRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private FixedExpenseRepository fixedExpenseRepository;
    @Autowired private PlannedExpenseRepository plannedExpenseRepository;

    private FinanceItemService service;
    private Member member;

    @BeforeEach
    void setUp() {
        // 한국 시간으로는 11월 12일 0시 30분, UTC로는 아직 11월 11일이다.
        Clock clock = Clock.fixed(Instant.parse("2026-11-11T15:30:00Z"), ZoneId.of("Asia/Seoul"));
        service = new FinanceItemService(memberRepository, incomeRepository,
                fixedExpenseRepository, plannedExpenseRepository, clock);
        member = memberRepository.save(Member.createLocal(null, "hash", "모아"));
    }

    @Test
    @DisplayName("예정지출의 지난 날짜는 한국 시간으로 판단한다")
    void judgesPastDateInKoreanTime() {
        Long memberId = member.getMemberId();
        assertEquals(TODAY, service.addPlannedExpense(memberId,
                new PlannedExpenseCreateRequest(null, 1_000L, TODAY)).plannedDate());

        assertError(FinanceErrorCode.PLANNED_DATE_PAST, () -> service.addPlannedExpense(memberId,
                new PlannedExpenseCreateRequest(null, 1_000L, TODAY.minusDays(1))));
    }

    @Test
    @DisplayName("이미 지난 예정지출도 날짜를 안 보내면 금액을 고칠 수 있고 날짜는 그대로다")
    void updatesPastItemWithoutDate() {
        PlannedExpense past = plannedExpenseRepository.save(PlannedExpense.builder().member(member)
                .amount(1_000L).plannedDate(TODAY.minusDays(3)).build());

        var updated = service.updatePlannedExpense(member.getMemberId(),
                past.getPlannedExpenseId(), new PlannedExpenseUpdateRequest(null, 2_000L, null));

        assertEquals(2_000L, updated.amount());
        assertEquals(TODAY.minusDays(3), updated.plannedDate());
    }

    @Test
    @DisplayName("없는 회원이면 401 오류를 던진다")
    void rejectsUnknownMember() {
        for (Long memberId : new Long[] {null, Long.MAX_VALUE}) {
            assertError(ErrorResponseCode.UNAUTHORIZED_REQUEST, () -> service.addIncome(memberId,
                    new MonthlyItemCreateRequest(null, 1_000L, 10)));
            assertError(ErrorResponseCode.UNAUTHORIZED_REQUEST,
                    () -> service.deleteFixedExpense(memberId, 1L));
        }
    }

    private void assertError(BaseResponseCode expected, Executable executable) {
        assertEquals(expected, assertThrows(BaseException.class, executable).getBaseResponseCode());
    }
}
