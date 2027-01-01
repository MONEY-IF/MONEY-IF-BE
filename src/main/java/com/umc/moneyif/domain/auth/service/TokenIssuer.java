package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.dto.LoginResponse;
import com.umc.moneyif.domain.auth.dto.LoginResult;
import com.umc.moneyif.domain.auth.entity.RefreshToken;
import com.umc.moneyif.domain.auth.jwt.JwtProperties;
import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.auth.jwt.TokenHasher;
import com.umc.moneyif.domain.auth.repository.RefreshTokenRepository;
import com.umc.moneyif.domain.member.entity.Member;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 로그인 상태를 만든다. 로그인과 가입이 같이 쓴다.
 *
 * <p>리프레시 토큰은 응답 본문이 아니라 쿠키로 나가므로 {@link LoginResult}에 따로
 * 담아 컨트롤러에 넘긴다. DB에는 해시만 남긴다.
 */
@Component
@RequiredArgsConstructor
public class TokenIssuer {

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProvider jwtProvider;
    private final JwtProperties jwtProperties;
    private final TokenHasher tokenHasher;
    private final Clock clock;

    /** 리프레시 토큰 행을 저장하므로 호출하는 쪽 트랜잭션 안에서 부른다. */
    public LoginResult issue(Member member) {
        String accessToken = jwtProvider.issueAccessToken(member.getMemberId());
        String refreshToken = jwtProvider.issueRefreshToken(member.getMemberId());

        LocalDateTime expiresAt = LocalDateTime.now(clock).plus(jwtProperties.refreshTokenExpiry());
        refreshTokenRepository.save(
                RefreshToken.issue(member, tokenHasher.hash(refreshToken), expiresAt));

        LoginResponse response = new LoginResponse(accessToken,
                jwtProperties.accessTokenExpiry().toSeconds());
        return new LoginResult(response, refreshToken);
    }
}
