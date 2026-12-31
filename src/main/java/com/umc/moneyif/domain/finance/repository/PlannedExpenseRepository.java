package com.umc.moneyif.domain.finance.repository;

import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlannedExpenseRepository extends JpaRepository<PlannedExpense, Long> {

    List<PlannedExpense> findAllByMember_MemberId(Long memberId);
}
