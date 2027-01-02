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
@Table(name = "income")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Income extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "income_id")
    private Long incomeId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(name = "name", length = 50)
    private String name;

    // 온보딩에서 날짜만 받으면 null이고, 잔액 계산에서 제외한다.
    @Column(name = "amount")
    private Long amount;

    // 매월 들어오는 날이다. 그날이 없는 달은 말일로 계산한다.
    @JdbcTypeCode(SqlTypes.TINYINT)
    @Column(name = "day_of_month", nullable = false)
    private Integer dayOfMonth;

    // 온보딩에서 고른 대표 수입일인지 나타낸다.
    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Builder
    public Income(Member member, String name, Long amount,
            Integer dayOfMonth, boolean primary) {
        this.member = member;
        this.name = name;
        this.amount = amount;
        this.dayOfMonth = dayOfMonth;
        this.primary = primary;
    }

    /** 대표 수입일 여부는 온보딩에서만 정하므로 여기서 바꾸지 않는다. */
    public void update(String name, Long amount, Integer dayOfMonth) {
        this.name = name;
        this.amount = amount;
        this.dayOfMonth = dayOfMonth;
    }
}
