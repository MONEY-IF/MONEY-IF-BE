package com.umc.moneyif.domain.auth.controller;

import com.umc.moneyif.domain.auth.dto.LoginRequest;
import com.umc.moneyif.domain.auth.dto.LoginResponse;
import com.umc.moneyif.domain.auth.dto.LoginResult;
import com.umc.moneyif.domain.auth.dto.SignupRequest;
import com.umc.moneyif.domain.auth.jwt.RefreshTokenCookieFactory;
import com.umc.moneyif.domain.auth.service.AuthService;
import com.umc.moneyif.domain.auth.service.SignupService;
import com.umc.moneyif.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "가입, 로그인과 토큰 발급")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SignupService signupService;
    private final RefreshTokenCookieFactory refreshTokenCookieFactory;

    @PostMapping("/login")
    @Operation(summary = "이메일 로그인",
            description = "액세스 토큰은 응답 본문으로, 리프레시 토큰은 HttpOnly 쿠키로 나갑니다. "
                    + "프론트는 요청에 credentials: 'include'를 켜야 쿠키가 오갑니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "로그인 성공"),
            @ApiResponse(responseCode = "400", description = "이메일 형식 오류 등 입력값 오류"),
            @ApiResponse(responseCode = "401",
                    description = "이메일·비밀번호 불일치(AUTH_401_4), "
                            + "카카오 가입 계정(AUTH_401_6)")
    })
    public ResponseEntity<SuccessResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request) {
        LoginResult result = authService.login(request);
        ResponseCookie cookie = refreshTokenCookieFactory.create(result.refreshToken());

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(SuccessResponse.from(result.response()));
    }

    @PostMapping("/signup")
    @Operation(summary = "이메일 회원가입",
            description = "이메일 인증을 마친 뒤 30분 안에 호출합니다. 인증번호 확인 응답의 "
                    + "verificationToken을 그대로 보냅니다. 약관 4개는 동의하지 않은 것도 "
                    + "isAgreed: false로 모두 보냅니다. 가입하면 바로 로그인된 상태가 되며, "
                    + "응답은 로그인과 같습니다(리프레시 토큰은 HttpOnly 쿠키).")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "가입 성공"),
            @ApiResponse(responseCode = "400",
                    description = "입력값 오류(문구를 그대로 표시), "
                            + "이메일 인증 안 됨·증명값 없음·만료·인증 후 번호 재발급(AUTH_400_5), "
                            + "필수 약관 미동의(AUTH_400_6)"),
            @ApiResponse(responseCode = "409",
                    description = "이메일로 가입된 이메일(AUTH_409_1), 카카오로 가입된 이메일(AUTH_409_2)")
    })
    public ResponseEntity<SuccessResponse<LoginResponse>> signup(
            @Valid @RequestBody SignupRequest request) {
        LoginResult result = signupService.signup(request);
        ResponseCookie cookie = refreshTokenCookieFactory.create(result.refreshToken());

        return ResponseEntity.status(HttpStatus.CREATED)
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(SuccessResponse.created(result.response()));
    }
}
