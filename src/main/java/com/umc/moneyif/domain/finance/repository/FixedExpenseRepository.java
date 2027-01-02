package com.umc.moneyif.domain.finance.repository;

import com.umc.moneyif.domain.finance.entity.FixedExpense;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FixedExpenseRepository extends JpaRepository<FixedExpense, Long> {

    List<FixedExpense> findAllByMember_MemberId(Long memberId);

    List<FixedExpense> findAllByMember_MemberIdOrderByFixedExpenseIdAsc(Long memberId);
}
