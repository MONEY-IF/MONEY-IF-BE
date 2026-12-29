package com.umc.moneyif.domain.reward.repository;

import com.umc.moneyif.domain.reward.entity.RewardGrant;
import com.umc.moneyif.domain.reward.entity.RewardType;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RewardGrantRepository extends JpaRepository<RewardGrant, Long> {

    boolean existsByMember_MemberIdAndRewardType(Long memberId, RewardType rewardType);

    /**
     * 해당 기간에서 이미 지급한 구간만 조회한다. 구간 값이 없는 다른 보상은 제외한다.
     * 기록 취소 후에도 남아 있는 지급 이력을 기준으로 예상 보상의 중복을 제외한다.
     */
    @Query("""
            select r.milestonePercent from RewardGrant r
            where r.savingsPeriod.savingsPeriodId = :periodId
              and r.milestonePercent is not null
            """)
    Set<Integer> findGrantedMilestones(@Param("periodId") Long periodId);
}
