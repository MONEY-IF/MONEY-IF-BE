package com.umc.moneyif.domain.finance.repository;

import com.umc.moneyif.domain.finance.entity.FinanceProfile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FinanceProfileRepository extends JpaRepository<FinanceProfile, Long> {

    Optional<FinanceProfile> findByMember_MemberId(Long memberId);
}
