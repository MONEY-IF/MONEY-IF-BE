package com.umc.moneyif.domain.finance.repository;

import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlannedExpenseRepository extends JpaRepository<PlannedExpense, Long> {

    List<PlannedExpense> findAllByMember_MemberId(Long memberId);

    /** 지난 예정지출은 빼고 오늘 이후 것만 날짜가 빠른 순서로 조회한다. */
    @Query("""
            select e from PlannedExpense e
            where e.member.memberId = :memberId
              and e.plannedDate >= :today
            order by e.plannedDate asc, e.plannedExpenseId asc
            """)
    List<PlannedExpense> findUpcoming(
            @Param("memberId") Long memberId, @Param("today") LocalDate today);
}
