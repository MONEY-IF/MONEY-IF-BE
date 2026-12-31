package com.umc.moneyif.domain.auth.entity;

import com.umc.moneyif.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이메일 인증번호. 가입 전에도 발급하므로 member를 참조하지 않는다.
 *
 * <p>인증번호는 평문으로 둔다. 수명이 5분이고 틀린 횟수로 막으며,
 * 컬럼도 VARCHAR(6)이라 해시를 넣을 자리가 없다.
 */
@Getter
@Entity
@Table(name = "email_verification")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmailVerification extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "email_verification_id")
    private Long emailVerificationId;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Column(name = "code", nullable = false, length = 6)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 20)
    private VerificationPurpose purpose;

    /** 틀린 횟수. 동시 요청에서도 어긋나지 않도록 UPDATE 한 방으로만 올린다. */
    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    private EmailVerification(String email, String code, VerificationPurpose purpose,
            LocalDateTime expiresAt) {
        this.email = email;
        this.code = code;
        this.purpose = purpose;
        this.attemptCount = 0;
        this.expiresAt = expiresAt;
    }

    public static EmailVerification issue(String email, String code,
            VerificationPurpose purpose, LocalDateTime expiresAt) {
        return new EmailVerification(email, code, purpose, expiresAt);
    }

    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isVerified() {
        return verifiedAt != null;
    }

    public boolean hasExceededAttempts(int maxAttempts) {
        return attemptCount >= maxAttempts;
    }

    public boolean matches(String input) {
        return code.equals(input);
    }

    public void verify(LocalDateTime verifiedAt) {
        this.verifiedAt = verifiedAt;
    }
}
