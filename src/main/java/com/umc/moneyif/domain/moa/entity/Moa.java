package com.umc.moneyif.domain.moa.entity;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.global.entity.BaseEntity;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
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
@Table(name = "moa")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Moa extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "moa_id")
    private Long moaId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    // 경험치와 실제 상태는 저축 기록 등록이 아니라 정산에서 변경한다.
    @Column(name = "total_experience", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalExperience;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false, length = 20)
    private MoaStatus status;

    @Column(name = "acorn_balance", nullable = false)
    private Long acornBalance;

    @Column(name = "last_home_visited_at")
    private LocalDateTime lastHomeVisitedAt;

    @Builder
    public Moa(Member member, BigDecimal totalExperience, MoaStatus status,
            Long acornBalance, LocalDateTime lastHomeVisitedAt) {
        this.member = member;
        this.totalExperience = totalExperience;
        this.status = status;
        this.acornBalance = acornBalance;
        this.lastHomeVisitedAt = lastHomeVisitedAt;
    }

    /** 보상 도토리만 더한다. 경험치와 실제 상태는 변경하지 않는다. */
    public void addAcorns(long amount) {
        if (amount < 0) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        try {
            // 계산에 실패하면 기존 잔액을 유지하고 요청 전체를 롤백할 수 있도록 예외를 전달한다.
            this.acornBalance = Math.addExact(this.acornBalance, amount);
        } catch (ArithmeticException exception) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
    }
}

