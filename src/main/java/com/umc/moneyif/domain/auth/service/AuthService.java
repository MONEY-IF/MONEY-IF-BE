package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.dto.LoginRequest;
import com.umc.moneyif.domain.auth.dto.LoginResponse;
import com.umc.moneyif.domain.auth.dto.LoginResult;
import com.umc.moneyif.domain.auth.entity.RefreshToken;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.jwt.JwtProperties;
import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.auth.jwt.TokenHasher;
import com.umc.moneyif.domain.auth.repository.RefreshTokenRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.entity.Provider;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final JwtProperties jwtProperties;
    private final TokenHasher tokenHasher;
    private final Clock clock;

    /**
     * 이메일과 비밀번호로 로그인한다.
     *
     * <p>이메일이 없을 때와 비밀번호가 틀렸을 때를 모두 LOGIN_FAILED로 내린다.
     * 어떤 이메일이 가입돼 있는지 알려주지 않기 위해서다.
     */
    @Transactional
    public LoginResult login(LoginRequest request) {
        Member member = memberRepository.findByEmail(normalize(request.email()))
                .orElseThrow(() -> new BaseException(AuthErrorCode.LOGIN_FAILED));

        // 탈퇴하면 email을 비우므로 위 조회에서 이미 걸러지지만, 혹시 남아 있어도 막는다.
        if (member.isWithdrawn()) {
            throw new BaseException(AuthErrorCode.LOGIN_FAILED);
        }
        // 카카오 회원은 비밀번호가 없다. 이 경우만은 이유를 알려줘야 한다.
        // 똑같이 LOGIN_FAILED로 내리면 비밀번호를 아무리 바꿔도 못 들어가고,
        // 비밀번호 재설정도 안 되니 영영 막히기 때문이다.
        if (member.getProvider() != Provider.LOCAL || member.getPassword() == null) {
            throw new BaseException(AuthErrorCode.SOCIAL_LOGIN_REQUIRED);
        }
        if (!passwordEncoder.matches(request.password(), member.getPassword())) {
            throw new BaseException(AuthErrorCode.LOGIN_FAILED);
        }

        return issueTokens(member);
    }

    /**
     * 토큰 두 개를 발급한다. 리프레시 토큰은 응답 본문이 아니라 쿠키로 나가므로
     * {@link LoginResult}에 따로 담아 컨트롤러에 넘긴다.
     */
    private LoginResult issueTokens(Member member) {
        String accessToken = jwtProvider.issueAccessToken(member.getMemberId());
        String refreshToken = jwtProvider.issueRefreshToken(member.getMemberId());

        LocalDateTime expiresAt = LocalDateTime.now(clock).plus(jwtProperties.refreshTokenExpiry());
        refreshTokenRepository.save(
                RefreshToken.issue(member, tokenHasher.hash(refreshToken), expiresAt));

        LoginResponse response = new LoginResponse(accessToken,
                jwtProperties.accessTokenExpiry().toSeconds());
        return new LoginResult(response, refreshToken);
    }

    // 가입할 때와 같은 방식으로 맞춘다.
    private String normalize(String email) {
        return email.trim().toLowerCase();
    }
}
