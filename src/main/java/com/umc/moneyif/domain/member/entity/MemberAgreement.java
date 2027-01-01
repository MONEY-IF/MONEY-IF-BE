package com.umc.moneyif.domain.member.entity;

import com.umc.moneyif.global.entity.BaseEntity;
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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 약관 동의 기록. 회원마다 약관 종류별로 한 행이다.
 *
 * <p>동의하지 않은 약관도 {@code isAgreed = false}로 남긴다. 선택 약관을 거절한
 * 기록이 있어야 나중에 다시 묻지 않는다.
 */
@Getter
@Entity
@Table(name = "member_agreement")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberAgreement extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_agreement_id")
    private Long memberAgreementId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(name = "terms_type", nullable = false, length = 30)
    private TermsType termsType;

    @Column(name = "is_agreed", nullable = false)
    private boolean agreed;

    /** 동의한 시각. 동의하지 않았으면 NULL. */
    @Column(name = "agreed_at")
    private LocalDateTime agreedAt;

    private MemberAgreement(Member member, TermsType termsType) {
        this.member = member;
        this.termsType = termsType;
    }

    public static MemberAgreement of(Member member, TermsType termsType, boolean agreed,
            LocalDateTime now) {
        MemberAgreement agreement = new MemberAgreement(member, termsType);
        agreement.change(agreed, now);
        return agreement;
    }

    /**
     * 동의 여부를 바꾼다. 이미 동의한 약관에 다시 동의하면 처음 동의한 시각을 유지한다.
     */
    public void change(boolean agreed, LocalDateTime now) {
        if (agreed && !this.agreed) {
            this.agreedAt = now;
        } else if (!agreed) {
            this.agreedAt = null;
        }
        this.agreed = agreed;
    }
}
