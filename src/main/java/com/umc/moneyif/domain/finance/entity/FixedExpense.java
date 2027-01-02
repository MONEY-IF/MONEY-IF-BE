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
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "fixed_expense")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FixedExpense extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "fixed_expense_id")
    private Long fixedExpenseId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "name", length = 50)
    private String name;

    @Column(name = "amount", nullable = false)
    private Long amount;

    // 매월 빠지는 날이다. 그날이 없는 달은 말일로 계산한다.
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "day_of_month", nullable = false)
    private Integer dayOfMonth;

    @Builder
    public FixedExpense(Member member, String name, Long amount, Integer dayOfMonth) {
        this.member = member;
        this.name = name;
        this.amount = amount;
        this.dayOfMonth = dayOfMonth;
    }

    public void update(String name, Long amount, Integer dayOfMonth) {
        this.name = name;
        this.amount = amount;
        this.dayOfMonth = dayOfMonth;
    }
}
