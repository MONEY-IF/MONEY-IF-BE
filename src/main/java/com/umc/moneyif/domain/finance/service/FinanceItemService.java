package com.umc.moneyif.domain.finance.service;

import com.umc.moneyif.domain.finance.dto.FixedExpenseResponse;
import com.umc.moneyif.domain.finance.dto.IncomeResponse;
import com.umc.moneyif.domain.finance.dto.MonthlyItemCreateRequest;
import com.umc.moneyif.domain.finance.dto.MonthlyItemUpdateRequest;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseCreateRequest;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseResponse;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseUpdateRequest;
import com.umc.moneyif.domain.finance.entity.FixedExpense;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.finance.exception.FinanceErrorCode;
import com.umc.moneyif.domain.finance.repository.FixedExpenseRepository;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.finance.repository.PlannedExpenseRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 들어오는 돈, 고정지출, 예정지출을 추가·수정·삭제한다. 수정은 보낸 값만 바꾼다. */
@Service
@RequiredArgsConstructor
@Transactional
public class FinanceItemService {

    private static final int MAX_YEAR = 9999;

    private final MemberRepository memberRepository;
    private final IncomeRepository incomeRepository;
    private final FixedExpenseRepository fixedExpenseRepository;
    private final PlannedExpenseRepository plannedExpenseRepository;
    private final Clock clock;

    /**
     * 대표 수입일은 회원당 하나이고 DB 제약이 없다. 대표는 온보딩에서만 정하므로,
     * 여기서 추가하는 수입은 항상 대표가 아니고 수정할 때도 대표 여부를 바꾸지 않는다.
     */
    public IncomeResponse addIncome(Long memberId, MonthlyItemCreateRequest request) {
        Member member = lockMember(memberId);
        return IncomeResponse.from(incomeRepository.save(Income.builder()
                .member(member)
                .name(blankToNull(request.name()))
                .amount(request.amount())
                .dayOfMonth(request.dayOfMonth())
                .primary(false)
                .build()));
    }

    public IncomeResponse updateIncome(Long memberId, Long id, MonthlyItemUpdateRequest request) {
        Income income = findIncome(memberId, id);
        income.update(nameOr(request.name(), income.getName()),
                sentOr(request.amount(), income.getAmount()),
                sentOr(request.dayOfMonth(), income.getDayOfMonth()));
        return IncomeResponse.from(income);
    }

    public void deleteIncome(Long memberId, Long id) {
        incomeRepository.delete(findIncome(memberId, id));
    }

    public FixedExpenseResponse addFixedExpense(Long memberId, MonthlyItemCreateRequest request) {
        Member member = lockMember(memberId);
        return FixedExpenseResponse.from(fixedExpenseRepository.save(FixedExpense.builder()
                .member(member)
                .name(blankToNull(request.name()))
                .amount(request.amount())
                .dayOfMonth(request.dayOfMonth())
                .build()));
    }

    public FixedExpenseResponse updateFixedExpense(
            Long memberId, Long id, MonthlyItemUpdateRequest request) {
        FixedExpense expense = findFixedExpense(memberId, id);
        expense.update(nameOr(request.name(), expense.getName()),
                sentOr(request.amount(), expense.getAmount()),
                sentOr(request.dayOfMonth(), expense.getDayOfMonth()));
        return FixedExpenseResponse.from(expense);
    }

    public void deleteFixedExpense(Long memberId, Long id) {
        fixedExpenseRepository.delete(findFixedExpense(memberId, id));
    }

    public PlannedExpenseResponse addPlannedExpense(
            Long memberId, PlannedExpenseCreateRequest request) {
        Member member = lockMember(memberId);
        checkPlannedDate(request.plannedDate());
        return PlannedExpenseResponse.from(plannedExpenseRepository.save(PlannedExpense.builder()
                .member(member)
                .name(blankToNull(request.name()))
                .amount(request.amount())
                .plannedDate(request.plannedDate())
                .build()));
    }

    public PlannedExpenseResponse updatePlannedExpense(
            Long memberId, Long id, PlannedExpenseUpdateRequest request) {
        PlannedExpense expense = findPlannedExpense(memberId, id);
        if (request.plannedDate() != null) {
            checkPlannedDate(request.plannedDate());
        }
        expense.update(nameOr(request.name(), expense.getName()),
                sentOr(request.amount(), expense.getAmount()),
                sentOr(request.plannedDate(), expense.getPlannedDate()));
        return PlannedExpenseResponse.from(expense);
    }

    public void deletePlannedExpense(Long memberId, Long id) {
        plannedExpenseRepository.delete(findPlannedExpense(memberId, id));
    }

    private Income findIncome(Long memberId, Long id) {
        lockMember(memberId);
        return own(memberId, incomeRepository.findById(id), Income::getMember);
    }

    private FixedExpense findFixedExpense(Long memberId, Long id) {
        lockMember(memberId);
        return own(memberId, fixedExpenseRepository.findById(id), FixedExpense::getMember);
    }

    private PlannedExpense findPlannedExpense(Long memberId, Long id) {
        lockMember(memberId);
        return own(memberId, plannedExpenseRepository.findById(id), PlannedExpense::getMember);
    }

    /** 다른 회원의 항목도 없는 항목과 똑같이 404로 답해, 그 번호가 있는지 알 수 없게 한다. */
    private <T> T own(Long memberId, Optional<T> item, Function<T, Member> owner) {
        return item.filter(found -> owner.apply(found).getMemberId().equals(memberId))
                .orElseThrow(() -> new BaseException(FinanceErrorCode.ITEM_NOT_FOUND));
    }

    /** 같은 항목을 동시에 고치거나 지워도 서로의 값을 덮어쓰지 않도록 회원 행을 잠근다. */
    private Member lockMember(Long memberId) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        return memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));
    }

    private void checkPlannedDate(LocalDate plannedDate) {
        // DB의 DATE는 9999년까지만 저장한다. 넘으면 500 대신 형식 오류로 답한다.
        if (plannedDate.getYear() > MAX_YEAR) {
            throw new BaseException(ErrorResponseCode.INVALID_HTTP_MESSAGE_BODY);
        }
        if (plannedDate.isBefore(LocalDate.now(clock))) {
            throw new BaseException(FinanceErrorCode.PLANNED_DATE_PAST);
        }
    }

    private String nameOr(String sent, String current) {
        return sent == null ? current : blankToNull(sent);
    }

    private <T> T sentOr(T sent, T current) {
        return sent == null ? current : sent;
    }

    private String blankToNull(String name) {
        return name == null || name.isBlank() ? null : name;
    }
}
