package com.umc.moneyif.domain.savings.entity;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "savings_period")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SavingsPeriod extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "savings_period_id")
    private Long savingsPeriodId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "base_amount", nullable = false)
    private Long baseAmount;

    @Column(name = "target_amount", nullable = false)
    private Long targetAmount;

    @Column(name = "is_rest", nullable = false)
    private boolean rest;

    @Column(name = "period_start_date", nullable = false)
    private LocalDate periodStartDate;

    @Column(name = "period_end_date", nullable = false)
    private LocalDate periodEndDate;

    @Builder
    public SavingsPeriod(Member member, Long baseAmount, Long targetAmount,
            boolean rest, LocalDate periodStartDate, LocalDate periodEndDate) {
        this.member = member;
        this.baseAmount = baseAmount;
        this.targetAmount = targetAmount;
        this.rest = rest;
        this.periodStartDate = periodStartDate;
        this.periodEndDate = periodEndDate;
    }
}
