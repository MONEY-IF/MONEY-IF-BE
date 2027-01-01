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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "savings_plan")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SavingsPlan extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "savings_plan_id")
    private Long savingsPlanId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    @Column(name = "monthly_amount", nullable = false)
    private Long monthlyAmount;

    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "saving_day")
    private Integer savingDay;

    @Column(name = "is_month_end", nullable = false)
    private boolean monthEnd;

    @Column(name = "purpose_name", length = 100)
    private String purposeName;

    @Column(name = "purpose_amount")
    private Long purposeAmount;

    @Column(name = "next_is_rest", nullable = false)
    private boolean nextRest;

    /** 다음 기간을 실제 생성할 때만 쉬기 예약을 한 번 소비한다. */
    public boolean consumeNextRest() {
        boolean rest = this.nextRest;
        this.nextRest = false;
        return rest;
    }

    @Builder
    public SavingsPlan(Member member, Long monthlyAmount, Integer savingDay,
            boolean monthEnd, String purposeName, Long purposeAmount) {
        this.member = member;
        this.monthlyAmount = monthlyAmount;
        this.savingDay = savingDay;
        this.monthEnd = monthEnd;
        this.purposeName = purposeName;
        this.purposeAmount = purposeAmount;
        this.nextRest = false;
    }
}
