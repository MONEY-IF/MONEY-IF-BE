package com.umc.moneyif.domain.savings.repository;

import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SavingsPlanRepository extends JpaRepository<SavingsPlan, Long> {

    boolean existsByMember_MemberId(Long memberId);

    Optional<SavingsPlan> findByMember_MemberId(Long memberId);
}
