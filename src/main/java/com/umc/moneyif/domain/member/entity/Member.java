package com.umc.moneyif.domain.member.entity;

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

@Getter
@Entity
@Table(name = "member")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_id")
    private Long memberId;

    /** 카카오 회원도 저장한다. 탈퇴 시 비워서 같은 이메일로 재가입할 수 있게 한다. */
    @Column(name = "email", length = 255)
    private String email;

    /** BCrypt 해시. 이메일 회원만 사용한다. */
    @Column(name = "password", length = 255)
    private String password;

    @Column(name = "nickname", length = 10)
    private String nickname;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", length = 20, nullable = false)
    private Provider provider;

    /** 카카오 회원번호. 카카오 회원만 사용하고, 탈퇴 시 비운다. */
    @Column(name = "provider_id", length = 100)
    private String providerId;

    /** 탈퇴 시각. 값이 있으면 탈퇴한 회원이다. */
    @Column(name = "withdrawn_at")
    private LocalDateTime withdrawnAt;

    private Member(String email, String password, String nickname,
            Provider provider, String providerId) {
        this.email = email;
        this.password = password;
        this.nickname = nickname;
        this.provider = provider;
        this.providerId = providerId;
    }

    /**
     * 이메일 가입. password에는 반드시 BCrypt 해시를 넘긴다.
     */
    public static Member createLocal(String email, String encodedPassword, String nickname) {
        return new Member(email, encodedPassword, nickname, Provider.LOCAL, null);
    }

    /**
     * 카카오 가입. 카카오가 이메일을 주지 않으면 email은 null로 둔다.
     */
    public static Member createKakao(String providerId, String email, String nickname) {
        return new Member(email, null, nickname, Provider.KAKAO, providerId);
    }

    public boolean isWithdrawn() {
        return withdrawnAt != null;
    }
}
