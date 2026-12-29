package com.umc.moneyif.domain.reward.entity;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "reward_grant", uniqueConstraints = {
        @UniqueConstraint(name = "uk_reward_grant_period_milestone",
                columnNames = {"savings_period_id", "milestone_percent"})
})
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RewardGrant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reward_grant_id")
    private Long rewardGrantId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "reward_type", nullable = false, length = 30)
    private RewardType rewardType;

    // 정산 보상에서만 연결하며 구간 보상·시작 가이드 보상에서는 비워 둔다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "savings_settlement_id")
    private SavingsSettlement savingsSettlement;

    @Column(name = "acorn_amount", nullable = false)
    private Long acornAmount;

    @Column(name = "granted_at", nullable = false)
    private LocalDateTime grantedAt;

    // 구간 보상일 때만 기간과 milestonePercent를 함께 채운다. 다른 보상은 둘 다 null이다.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "savings_period_id")
    private SavingsPeriod savingsPeriod;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "milestone_percent")
    private Integer milestonePercent;

    @Builder
    public RewardGrant(Member member, RewardType rewardType, SavingsSettlement savingsSettlement,
            Long acornAmount,
            LocalDateTime grantedAt, SavingsPeriod savingsPeriod,
            Integer milestonePercent) {
        this.member = member;
        this.rewardType = rewardType;
        this.savingsSettlement = savingsSettlement;
        this.acornAmount = acornAmount;
        this.grantedAt = grantedAt;
        this.savingsPeriod = savingsPeriod;
        this.milestonePercent = milestonePercent;
    }
}

