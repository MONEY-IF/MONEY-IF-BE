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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "planned_expense")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlannedExpense extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "planned_expense_id")
    private Long plannedExpenseId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "name", length = 50)
    private String name;

    @Column(name = "amount", nullable = false)
    private Long amount;

    @Column(name = "planned_date", nullable = false)
    private LocalDate plannedDate;

    @Builder
    public PlannedExpense(Member member, String name, Long amount, LocalDate plannedDate) {
        this.member = member;
        this.name = name;
        this.amount = amount;
        this.plannedDate = plannedDate;
    }

    public void update(String name, Long amount, LocalDate plannedDate) {
        this.name = name;
        this.amount = amount;
        this.plannedDate = plannedDate;
    }
}
