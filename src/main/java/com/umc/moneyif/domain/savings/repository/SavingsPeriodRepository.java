package com.umc.moneyif.domain.savings.repository;

import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SavingsPeriodRepository extends JpaRepository<SavingsPeriod, Long> {
}
