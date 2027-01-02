package com.umc.moneyif.domain.finance.repository;

import com.umc.moneyif.domain.finance.entity.Income;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncomeRepository extends JpaRepository<Income, Long> {

    List<Income> findAllByMember_MemberId(Long memberId);

    List<Income> findAllByMember_MemberIdOrderByIncomeIdAsc(Long memberId);
}
