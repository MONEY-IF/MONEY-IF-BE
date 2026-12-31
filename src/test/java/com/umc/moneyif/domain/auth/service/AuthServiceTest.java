package com.umc.moneyif.domain.auth.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.auth.dto.LoginRequest;
import com.umc.moneyif.domain.auth.dto.LoginResponse;
import com.umc.moneyif.domain.auth.dto.LoginResult;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.jwt.JwtProperties;
import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.auth.jwt.TokenHasher;
import com.umc.moneyif.domain.auth.repository.RefreshTokenRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

/** 실제 DB에 붙어서 돌린다. 리프레시 토큰이 해시로만 저장되는지 직접 확인해야 하기 때문이다. */
@SpringBootTest
class AuthServiceTest {

    private static final String EMAIL = "login-test@moneyif.test";
    private static final String KAKAO_EMAIL = "kakao-test@moneyif.test";
    private static final String RAW_PASSWORD = "password1234!";

    @Autowired private AuthService authService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TokenHasher tokenHasher;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private JwtProperties jwtProperties;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Member member;

    @BeforeEach
    void setUp() {
        clean();
        member = memberRepository.save(
                Member.createLocal(EMAIL, passwordEncoder.encode(RAW_PASSWORD), "리오"));
    }

    @AfterEach
    void clean() {
        for (String email : List.of(EMAIL, KAKAO_EMAIL)) {
            jdbcTemplate.update("""
                    delete from refresh_token
                    where member_id in (select member_id from member where email = ?)
                    """, email);
            jdbcTemplate.update("delete from member where email = ?", email);
        }
    }

    @Test
    @DisplayName("올바른 비밀번호로 로그인하면 토큰 두 개를 발급한다")
    void issuesBothTokensOnLogin() {
        LoginResult result = authService.login(new LoginRequest(EMAIL, RAW_PASSWORD));

        assertNotNull(result.response().accessToken());
        assertNotNull(result.refreshToken());
        // 리프레시 토큰은 쿠키로 나가므로 응답 본문 DTO에는 자리가 없어야 한다.
        assertEquals(2, LoginResponse.class.getRecordComponents().length,
                "LoginResponse에 필드가 늘었다. 리프레시 토큰이 본문에 섞이지 않았는지 확인할 것");
        assertEquals(jwtProperties.accessTokenExpiry().toSeconds(), result.response().accessTokenExpiresIn());

        // 각 토큰이 제 용도로만 통해야 한다.
        assertEquals(member.getMemberId(),
                jwtProvider.getMemberIdFromAccessToken(result.response().accessToken()));
        assertEquals(member.getMemberId(),
                jwtProvider.getMemberIdFromRefreshToken(result.refreshToken()));
    }

    @Test
    @DisplayName("리프레시 토큰은 원본이 아니라 해시로만 저장된다")
    void storesOnlyHashOfRefreshToken() {
        LoginResult result = authService.login(new LoginRequest(EMAIL, RAW_PASSWORD));

        // DB 어디에도 원본 문자열이 없어야 한다.
        Long rawMatches = jdbcTemplate.queryForObject(
                "select count(*) from refresh_token where token_hash = ?",
                Long.class, result.refreshToken());
        assertEquals(0L, rawMatches, "원본 토큰이 그대로 저장되면 안 된다");

        // 해시로는 찾아져야 한다.
        assertTrue(refreshTokenRepository
                .findByTokenHash(tokenHasher.hash(result.refreshToken())).isPresent());

        String stored = jdbcTemplate.queryForObject("""
                select r.token_hash from refresh_token r
                join member m on m.member_id = r.member_id
                where m.email = ?
                """, String.class, EMAIL);
        assertTrue(stored.matches("[0-9a-f]{64}"), "SHA-256 hex 64자여야 한다: " + stored);
    }

    @Test
    @DisplayName("비밀번호가 틀리면 로그인 실패")
    void rejectsWrongPassword() {
        BaseException e = assertThrows(BaseException.class,
                () -> authService.login(new LoginRequest(EMAIL, "wrong-password")));
        assertEquals(AuthErrorCode.LOGIN_FAILED, e.getBaseResponseCode());
        assertEquals(0L, refreshTokenCountOfTestMember(), "실패했는데 토큰이 저장되면 안 된다");
    }

    /** 테이블 전체가 아니라 이 테스트가 만든 회원 것만 센다. */
    private long refreshTokenCountOfTestMember() {
        return jdbcTemplate.queryForObject(
                "select count(*) from refresh_token where member_id = ?",
                Long.class, member.getMemberId());
    }

    @Test
    @DisplayName("없는 이메일과 비밀번호 불일치는 같은 코드로 내려간다")
    void doesNotRevealWhetherEmailExists() {
        BaseException unknownEmail = assertThrows(BaseException.class,
                () -> authService.login(new LoginRequest("nobody@moneyif.test", RAW_PASSWORD)));
        BaseException wrongPassword = assertThrows(BaseException.class,
                () -> authService.login(new LoginRequest(EMAIL, "wrong-password")));

        assertEquals(unknownEmail.getBaseResponseCode(), wrongPassword.getBaseResponseCode());
        assertEquals(AuthErrorCode.LOGIN_FAILED, unknownEmail.getBaseResponseCode());
    }

    @Test
    @DisplayName("카카오로 가입한 계정은 이메일 로그인을 막고 이유를 알려준다")
    void rejectsKakaoMemberWithGuidance() {
        memberRepository.save(Member.createKakao("kakao-12345", KAKAO_EMAIL, "카카오"));

        BaseException e = assertThrows(BaseException.class,
                () -> authService.login(new LoginRequest(KAKAO_EMAIL, RAW_PASSWORD)));
        assertEquals(AuthErrorCode.SOCIAL_LOGIN_REQUIRED, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("탈퇴한 회원은 로그인할 수 없다")
    void rejectsWithdrawnMember() {
        jdbcTemplate.update("update member set withdrawn_at = now() where email = ?", EMAIL);

        BaseException e = assertThrows(BaseException.class,
                () -> authService.login(new LoginRequest(EMAIL, RAW_PASSWORD)));
        assertEquals(AuthErrorCode.LOGIN_FAILED, e.getBaseResponseCode());
    }

    @Test
    @DisplayName("이메일의 대소문자와 앞뒤 공백은 무시한다")
    void normalizesEmail() {
        LoginResult result = authService.login(
                new LoginRequest("  LOGIN-TEST@MoneyIF.test  ", RAW_PASSWORD));
        assertNotNull(result.response().accessToken());
    }

    @Test
    @DisplayName("비밀번호는 평문으로 저장되지 않는다")
    void storesPasswordAsHash() {
        String stored = jdbcTemplate.queryForObject(
                "select password from member where email = ?", String.class, EMAIL);

        assertFalse(RAW_PASSWORD.equals(stored), "평문이 저장되면 안 된다");
        assertTrue(stored.startsWith("$2"), "BCrypt 해시여야 한다: " + stored);
    }
}
