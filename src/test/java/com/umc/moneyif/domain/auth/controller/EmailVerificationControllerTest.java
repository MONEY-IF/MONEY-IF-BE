package com.umc.moneyif.domain.auth.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.dto.EmailVerificationConfirmResponse;
import com.umc.moneyif.domain.auth.dto.EmailVerificationRequest;
import com.umc.moneyif.domain.auth.dto.EmailVerificationResponse;
import com.umc.moneyif.domain.auth.dto.RetryAfter;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.service.EmailVerificationService;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.exception.GlobalExceptionHandler;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** 프론트에 나가는 응답 모양과 상태 코드를 고정한다. */
class EmailVerificationControllerTest {

    private static final String SEND_URL = "/api/auth/email-verifications";
    private static final String CONFIRM_URL = "/api/auth/email-verifications/confirm";

    private final EmailVerificationService service = mock(EmailVerificationService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new EmailVerificationController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("발송에 성공하면 만료 시각과 재발송 대기 초를 돌려준다")
    void returnsExpiryOnSend() throws Exception {
        when(service.send(any())).thenReturn(
                new EmailVerificationResponse(LocalDateTime.of(2026, 1, 1, 12, 5), 60L));

        mvc.perform(post(SEND_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.data.expiresAt").value("2026-01-01T12:05:00"))
                .andExpect(jsonPath("$.data.resendAvailableAfter").value(60));
    }

    @Test
    @DisplayName("재발송 대기 중이면 429와 함께 남은 초를 data에 담아준다")
    void returns429WithRetryAfter() throws Exception {
        doThrow(new BaseException(AuthErrorCode.VERIFICATION_RESEND_TOO_SOON, new RetryAfter(42L)))
                .when(service).send(any());

        mvc.perform(post(SEND_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("AUTH_429_1"))
                .andExpect(jsonPath("$.httpStatus").value(429))
                .andExpect(jsonPath("$.data.retryAfterSeconds").value(42));
    }

    @Test
    @DisplayName("24시간 횟수를 넘기면 429를 주되 data는 비운다")
    void returns429WithoutDataOnDailyLimit() throws Exception {
        doThrow(new BaseException(AuthErrorCode.VERIFICATION_DAILY_LIMIT_EXCEEDED))
                .when(service).send(any());

        mvc.perform(post(SEND_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com"}
                                """))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("AUTH_429_2"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @Test
    @DisplayName("이미 가입된 이메일이면 409를 준다")
    void returns409ForRegisteredEmail() throws Exception {
        doThrow(new BaseException(AuthErrorCode.EMAIL_ALREADY_REGISTERED))
                .when(service).send(any());

        mvc.perform(post(SEND_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH_409_1"));
    }

    @Test
    @DisplayName("이메일 형식이 아니면 서비스까지 가지 않고 400으로 막는다")
    void rejectsMalformedEmail() throws Exception {
        mvc.perform(post(SEND_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "그냥문자열"}
                                """))
                .andExpect(status().isBadRequest());

        verify(service, never()).send(any());
    }

    @Test
    @DisplayName("이메일 앞뒤에 공백이 있어도 400으로 막지 않는다")
    void trimsSurroundingSpacesBeforeValidation() throws Exception {
        // @Email 검증이 서비스보다 먼저 돌기 때문에, 공백을 여기서 떼지 않으면
        // 주소를 복사해 붙인 사용자가 인증번호를 받지 못한다.
        when(service.send(any())).thenReturn(
                new EmailVerificationResponse(LocalDateTime.of(2026, 1, 1, 12, 5), 60L));

        mvc.perform(post(SEND_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "  a@b.com  "}
                                """))
                .andExpect(status().isOk());

        verify(service).send(new EmailVerificationRequest("a@b.com"));
    }

    @Test
    @DisplayName("확인에 성공하면 인증이 언제까지 유효한지와 가입용 증명값을 알려준다")
    void returnsVerifiedUntilOnConfirm() throws Exception {
        when(service.confirm(any())).thenReturn(new EmailVerificationConfirmResponse(
                LocalDateTime.of(2026, 1, 1, 12, 30), "proof-token"));

        mvc.perform(post(CONFIRM_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com", "code": "123456"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.data.verifiedUntil").value("2026-01-01T12:30:00"))
                .andExpect(jsonPath("$.data.verificationToken").value("proof-token"));
    }

    @Test
    @DisplayName("6자리 숫자가 아닌 인증번호는 400으로 막는다")
    void rejectsMalformedCode() throws Exception {
        mvc.perform(post(CONFIRM_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com", "code": "12345"}
                                """))
                .andExpect(status().isBadRequest());

        verify(service, never()).confirm(any());
    }

    @Test
    @DisplayName("5번 틀린 뒤에는 시도 횟수 초과로 알려준다")
    void returnsAttemptExceeded() throws Exception {
        doThrow(new BaseException(AuthErrorCode.VERIFICATION_ATTEMPT_EXCEEDED))
                .when(service).confirm(any());

        mvc.perform(post(CONFIRM_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com", "code": "123456"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_400_4"));
    }
}
