package com.umc.moneyif.domain.savings.repository;

import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SavingsSettlementRepository extends JpaRepository<SavingsSettlement, Long> {

    // 정산 이력이 있는 기간은 정산 완료로 판단해 기록 변경을 차단한다.
    boolean existsBySavingsPeriod_SavingsPeriodId(Long periodId);
}
