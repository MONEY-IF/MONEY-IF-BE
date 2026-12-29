package com.umc.moneyif.domain.savings.repository;

import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavingsPeriodRepository extends JpaRepository<SavingsPeriod, Long> {

    /**
     * 본인의 기간 중 실제 저축일이 속한 기간을 조회한다. 시작일과 마감일을 모두 포함한다.
     * 가입일 조건을 두지 않으므로 첫 기간 안의 가입 전 저축 날짜도 조회할 수 있다.
     */
    @Query("""
            select p from SavingsPeriod p
            where p.member.memberId = :memberId
              and :savedOn between p.periodStartDate and p.periodEndDate
            """)
    Optional<SavingsPeriod> findByMemberAndSavedOn(
            @Param("memberId") Long memberId, @Param("savedOn") LocalDate savedOn);
}
