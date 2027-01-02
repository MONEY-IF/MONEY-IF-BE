package com.umc.moneyif.domain.finance.entity;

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
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "finance_profile")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FinanceProfile extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "finance_profile_id")
    private Long financeProfileId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    // 음수가 될 수 있고, 아직 입력하지 않았으면 null이다.
    @Column(name = "balance")
    private Long balance;

    // 잔액을 입력하거나 맞다고 확인한 날이다. balance와 함께 있거나 함께 비어 있다.
    @Column(name = "balance_entered_on")
    private LocalDate balanceEnteredOn;

    @Column(name = "daily_living_cost")
    private Long dailyLivingCost;

    @Column(name = "floor_amount", nullable = false)
    private Long floorAmount;

    @Builder
    public FinanceProfile(Member member, Long balance, LocalDate balanceEnteredOn,
            Long dailyLivingCost, Long floorAmount) {
        this.member = member;
        this.balance = balance;
        this.balanceEnteredOn = balanceEnteredOn;
        this.dailyLivingCost = dailyLivingCost;
        // 마지노선을 비우면 0원으로 저장한다.
        this.floorAmount = floorAmount == null ? 0L : floorAmount;
    }

    /** 금액이 같아도 오늘 확인한 잔액이므로 입력일을 함께 바꾼다. */
    public void updateBalance(long balance, LocalDate enteredOn) {
        this.balance = balance;
        this.balanceEnteredOn = enteredOn;
    }

    public void updateDailyLivingCost(long dailyLivingCost) {
        this.dailyLivingCost = dailyLivingCost;
    }

    public void updateFloorAmount(long floorAmount) {
        this.floorAmount = floorAmount;
    }
}
