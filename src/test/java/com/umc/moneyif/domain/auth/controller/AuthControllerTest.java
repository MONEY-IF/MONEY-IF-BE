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

import com.umc.moneyif.domain.auth.dto.LoginRequest;
import com.umc.moneyif.domain.auth.dto.LoginResponse;
import com.umc.moneyif.domain.auth.exception.AuthErrorCode;
import com.umc.moneyif.domain.auth.service.AuthService;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** 프론트에 나가는 응답 모양을 고정한다. */
class AuthControllerTest {

    private static final String LOGIN_URL = "/api/auth/login";

    private final AuthService authService = mock(AuthService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new AuthController(authService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("로그인에 성공하면 토큰 두 개와 만료까지 남은 초를 돌려준다")
    void returnsTokens() throws Exception {
        when(authService.login(any()))
                .thenReturn(new LoginResponse("access-token", "refresh-token", 1800L));

        mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com", "password": "password1234!"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("access-token"))
                .andExpect(jsonPath("$.data.refreshToken").value("refresh-token"))
                .andExpect(jsonPath("$.data.accessTokenExpiresIn").value(1800));
    }

    @Test
    @DisplayName("로그인 실패는 401로 내려간다")
    void returns401OnLoginFailure() throws Exception {
        doThrow(new BaseException(AuthErrorCode.LOGIN_FAILED)).when(authService).login(any());

        mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com", "password": "wrong"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_4"))
                .andExpect(jsonPath("$.message").value("이메일 또는 비밀번호가 올바르지 않습니다."));
    }

    @Test
    @DisplayName("카카오 가입 계정이면 카카오로 로그인하라고 안내한다")
    void returnsSocialLoginGuidance() throws Exception {
        doThrow(new BaseException(AuthErrorCode.SOCIAL_LOGIN_REQUIRED))
                .when(authService).login(any());

        mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com", "password": "password1234!"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_6"));
    }

    @Test
    @DisplayName("이메일 형식이 아니면 서비스까지 가지 않고 400으로 막는다")
    void rejectsMalformedEmail() throws Exception {
        mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "그냥문자열", "password": "password1234!"}
                                """))
                .andExpect(status().isBadRequest());

        verify(authService, never()).login(any());
    }

    @Test
    @DisplayName("이메일 앞뒤에 공백이 있어도 400으로 막지 않는다")
    void trimsSurroundingSpacesBeforeValidation() throws Exception {
        // @Email 검증이 서비스보다 먼저 돌기 때문에, 공백을 여기서 떼지 않으면
        // 주소를 복사해 붙인 사용자가 로그인조차 못 한다.
        when(authService.login(any()))
                .thenReturn(new LoginResponse("access-token", "refresh-token", 1800L));

        mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "  a@b.com  ", "password": "password1234!"}
                                """))
                .andExpect(status().isOk());

        verify(authService).login(new LoginRequest("a@b.com", "password1234!"));
    }

    @Test
    @DisplayName("비밀번호가 비어 있으면 400으로 막는다")
    void rejectsBlankPassword() throws Exception {
        mvc.perform(post(LOGIN_URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "a@b.com", "password": ""}
                                """))
                .andExpect(status().isBadRequest());

        verify(authService, never()).login(any());
    }
}
