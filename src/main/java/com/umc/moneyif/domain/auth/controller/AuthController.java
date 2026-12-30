package com.umc.moneyif.domain.auth.controller;

import com.umc.moneyif.domain.auth.dto.LoginRequest;
import com.umc.moneyif.domain.auth.dto.LoginResponse;
import com.umc.moneyif.domain.auth.service.AuthService;
import com.umc.moneyif.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "인증", description = "로그인과 토큰 발급")
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    @Operation(summary = "이메일 로그인",
            description = "이메일과 비밀번호로 액세스 토큰과 리프레시 토큰을 발급합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "로그인 성공"),
            @ApiResponse(responseCode = "400", description = "이메일 형식 오류 등 입력값 오류"),
            @ApiResponse(responseCode = "401",
                    description = "이메일·비밀번호 불일치(AUTH_401_4), "
                            + "카카오 가입 계정(AUTH_401_6)")
    })
    public ResponseEntity<SuccessResponse<LoginResponse>> login(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(SuccessResponse.from(authService.login(request)));
    }
}
