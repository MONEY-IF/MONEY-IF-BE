package com.umc.moneyif.domain.savings.entity;

import com.umc.moneyif.domain.moa.entity.MoaStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "savings_settlement")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SavingsSettlement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "savings_settlement_id")
    private Long savingsSettlementId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "savings_period_id", nullable = false, unique = true)
    private SavingsPeriod savingsPeriod;

    @Column(name = "target_amount", nullable = false)
    private Long targetAmount;

    @Column(name = "saved_amount", nullable = false)
    private Long savedAmount;

    @Column(name = "achievement_rate", nullable = false, precision = 7, scale = 2)
    private BigDecimal achievementRate;

    @Column(name = "experience_amount", nullable = false, precision = 7, scale = 2)
    private BigDecimal experienceAmount;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status_before", nullable = false, length = 20)
    private MoaStatus statusBefore;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status_after", nullable = false, length = 20)
    private MoaStatus statusAfter;

    @Column(name = "settled_at", nullable = false)
    private LocalDateTime settledAt;

    @Builder
    public SavingsSettlement(SavingsPeriod savingsPeriod, Long targetAmount, Long savedAmount,
            BigDecimal achievementRate, BigDecimal experienceAmount,
            MoaStatus statusBefore, MoaStatus statusAfter, LocalDateTime settledAt) {
        this.savingsPeriod = savingsPeriod;
        this.targetAmount = targetAmount;
        this.savedAmount = savedAmount;
        this.achievementRate = achievementRate;
        this.experienceAmount = experienceAmount;
        this.statusBefore = statusBefore;
        this.statusAfter = statusAfter;
        this.settledAt = settledAt;
    }
}

