package com.umc.moneyif.domain.savings.repository;

import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavingsRecordRepository extends JpaRepository<SavingsRecord, Long> {

    // 실제 저축일이 아닌 등록 시각 기준이며, 같은 시각이면 기록 ID가 큰 것을 선택한다.
    Optional<SavingsRecord> findFirstBySavingsPeriod_Member_MemberIdOrderByCreatedAtDescSavingsRecordIdDesc(
            Long memberId);

    /**
     * 해당 기간에 저장된 저축 금액을 합산한다. 기록이 없으면 null 대신 0을 반환한다.
     * 미리보기에서는 이 합계에 입력 금액을 더해 저장 후 예상 합계를 계산한다.
     */
    @Query("""
            select coalesce(sum(r.amount), 0) from SavingsRecord r
            where r.savingsPeriod.savingsPeriodId = :periodId
            """)
    long sumAmountByPeriodId(@Param("periodId") Long periodId);
}
