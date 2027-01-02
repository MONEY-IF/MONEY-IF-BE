package com.umc.moneyif.domain.auth.controller;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmResponse;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationResponse;
import com.umc.moneyif.domain.auth.service.EmailVerificationService;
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

@Tag(name = "이메일 인증", description = "가입용 이메일 인증번호 발송과 확인")
@RestController
@RequestMapping("/api/auth/email-verifications")
@RequiredArgsConstructor
public class EmailVerificationController {

    private final EmailVerificationService emailVerificationService;

    @PostMapping
    @Operation(summary = "인증번호 발송",
            description = "가입용 인증번호를 메일로 보냅니다. 유효 시간은 5분입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "발송 성공"),
            @ApiResponse(responseCode = "400", description = "이메일 형식 오류"),
            @ApiResponse(responseCode = "409", description = "이메일로 가입된 이메일(AUTH_409_1), 카카오로 가입된 이메일(AUTH_409_2)"),
            @ApiResponse(responseCode = "429",
                    description = "재발송 대기 중(AUTH_429_1, data.retryAfterSeconds에 남은 초) "
                            + "또는 24시간 횟수 초과(AUTH_429_2)"),
            @ApiResponse(responseCode = "500", description = "메일 발송 실패 등 서버 오류")
    })
    public ResponseEntity<SuccessResponse<EmailVerificationResponse>> send(
            @Valid @RequestBody EmailVerificationRequest request) {
        EmailVerificationResponse response = emailVerificationService.send(request);
        return ResponseEntity.ok(SuccessResponse.from(response));
    }

    @PostMapping("/confirm")
    @Operation(summary = "인증번호 확인",
            description = "가장 최근에 발급된 인증번호만 유효합니다. 5번 틀리면 다시 요청해야 합니다. "
                    + "성공하면 verificationToken을 주며, 가입 요청에 그대로 넣어 보냅니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "인증 성공"),
            @ApiResponse(responseCode = "400",
                    description = "인증번호 없음(AUTH_400_1), 만료(AUTH_400_2), "
                            + "불일치(AUTH_400_3), 시도 횟수 초과(AUTH_400_4)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<EmailVerificationConfirmResponse>> confirm(
            @Valid @RequestBody EmailVerificationConfirmRequest request) {
        EmailVerificationConfirmResponse response = emailVerificationService.confirm(request);
        return ResponseEntity.ok(SuccessResponse.from(response));
    }
}
