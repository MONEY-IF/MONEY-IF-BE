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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 인증번호 발송 요청이 잡는 자리. 이메일+용도마다 하나씩이다.
 *
 * <p>담고 있는 값은 없다. 존재 자체가 잠글 대상이다. 발송 요청은 이 행을
 * FOR UPDATE NOWAIT으로 먼저 잡은 뒤에야 1분·24시간 제한을 검사한다.
 * 같은 이메일로 동시에 들어온 요청은 자리를 잡지 못하고 바로 429를 받는다.
 *
 * <p>한 번 만들면 지우지 않는다. 지우면 다음 요청이 다시 만들어야 하고,
 * 그 사이가 또 경합 구간이 된다.
 */
@Getter
@Entity
@Table(name = "email_verification_lock")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EmailVerificationLock extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "email_verification_lock_id")
    private Long emailVerificationLockId;

    @Column(name = "email", nullable = false, length = 255)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, length = 20)
    private VerificationPurpose purpose;

    private EmailVerificationLock(String email, VerificationPurpose purpose) {
        this.email = email;
        this.purpose = purpose;
    }

    public static EmailVerificationLock create(String email, VerificationPurpose purpose) {
        return new EmailVerificationLock(email, purpose);
    }
}
