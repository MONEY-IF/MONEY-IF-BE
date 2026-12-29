package com.umc.moneyif.domain.reward.repository;

import com.umc.moneyif.domain.reward.entity.AcornTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcornTransactionRepository extends JpaRepository<AcornTransaction, Long> {
}
