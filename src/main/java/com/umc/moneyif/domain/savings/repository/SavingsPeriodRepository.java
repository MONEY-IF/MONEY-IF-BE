package com.umc.moneyif.domain.savings.repository;

import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SavingsPeriodRepository extends JpaRepository<SavingsPeriod, Long> {

    // 정산·쉬기 여부와 무관하게 마지막 생성 기간 다음부터 누락된 기간을 이어 만든다.
    Optional<SavingsPeriod> findFirstByMember_MemberIdOrderByPeriodEndDateDescSavingsPeriodIdDesc(
            Long memberId);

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

    // 마감 당일은 제외하며, 정산 이력이 없는 유효 목표 기간만 오래된 순서로 조회한다.
    @Query("""
            select p from SavingsPeriod p
            where p.member.memberId = :memberId
              and p.periodEndDate < :today
              and p.rest = false
              and p.targetAmount > 0
              and not exists (
                  select s.savingsSettlementId from SavingsSettlement s
                  where s.savingsPeriod = p
              )
            order by p.periodStartDate asc, p.savingsPeriodId asc
            """)
    List<SavingsPeriod> findPendingSettlements(
            @Param("memberId") Long memberId, @Param("today") LocalDate today);

    /** 정산 전 기록 보충용: 지정한 직전 마감일의 유효한 미정산 기간만 조회한다. */
    @Query("""
            select p from SavingsPeriod p
            where p.member.memberId = :memberId
              and p.periodEndDate = :periodEndDate
              and p.periodEndDate < :today
              and p.rest = false
              and p.targetAmount > 0
              and not exists (
                  select s.savingsSettlementId from SavingsSettlement s
                  where s.savingsPeriod = p
              )
            """)
    Optional<SavingsPeriod> findPendingSettlementByEndDate(
            @Param("memberId") Long memberId,
            @Param("periodEndDate") LocalDate periodEndDate,
            @Param("today") LocalDate today);
}
