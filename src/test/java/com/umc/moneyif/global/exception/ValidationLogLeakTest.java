package com.umc.moneyif.global.exception;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.MethodParameter;
import org.springframework.core.convert.ConversionFailedException;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 검증에 실패했을 때 사용자가 보낸 값이 로그에 남지 않는지 확인한다.
 *
 * <p>예전에는 {@code log.error("... : {}", e.getMessage(), e)} 때문에 입력값이
 * {@code rejected value [...]} 형태로 두 번 남았다. 메시지 줄에서 한 번,
 * 마지막 인자로 넘긴 예외의 스택트레이스에서 또 한 번이다. 그래서 둘 중 하나만
 * 고치면 값이 그대로 남는다. 아래 테스트는 양쪽을 함께 본다.
 *
 * <p>가장 위험한 것은 비밀번호다. 지금은 비밀번호에 걸린 조건이 적어 새지 않지만,
 * 가입 API에서 길이·구성 규칙이 붙는 순간 규칙에 걸린 비밀번호가 원문으로 남는다.
 * 여기에 쓰는 값들은 전부 실제로 쓰지 않는 가짜다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class ValidationLogLeakTest {

    private static final String FAKE_PASSWORD = "ZZZ-never-a-real-password-8471";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private GlobalExceptionHandler handler;

    @Test
    @DisplayName("이메일 형식이 틀려도 보낸 이메일과 비밀번호가 로그에 남지 않는다")
    void doesNotLogLoginInput(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"zzz-not-an-email-3391","password":"%s"}"""
                                .formatted(FAKE_PASSWORD)))
                .andExpect(status().isBadRequest());

        assertFalse(output.getAll().contains(FAKE_PASSWORD), "비밀번호가 로그에 남았다");
        assertFalse(output.getAll().contains("zzz-not-an-email-3391"), "이메일이 로그에 남았다");
        assertFalse(output.getAll().contains("rejected value"),
                "바인딩 결과가 통째로 남았다. 입력값이 포함된다");
    }

    @Test
    @DisplayName("비밀번호가 검증에 걸려도 비밀번호가 로그에 남지 않는다")
    void doesNotLogRejectedPassword(CapturedOutput output) throws Exception {
        // 지금 비밀번호에 걸린 조건은 @NotBlank뿐이라 공백으로만 검증을 깨뜨릴 수 있다.
        // 가입 API에서 길이·구성 규칙이 붙으면 이 경로로 원문이 흐른다.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"log-leak@moneyif.test","password":"   "}"""))
                .andExpect(status().isBadRequest());

        assertFalse(output.getAll().contains("rejected value"), "입력값이 로그에 남았다");
        assertTrue(output.getAll().contains("password: 비밀번호는 필수입니다."),
                "원인 파악에 필요한 필드 이름과 안내 문구까지 사라졌다");
    }

    @Test
    @DisplayName("인증번호 형식이 틀려도 보낸 번호가 로그에 남지 않는다")
    void doesNotLogVerificationCode(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/auth/email-verifications/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"log-leak@moneyif.test","code":"zzz-code-7742"}"""))
                .andExpect(status().isBadRequest());

        assertFalse(output.getAll().contains("zzz-code-7742"), "인증번호가 로그에 남았다");
    }

    /**
     * 지금은 Jackson이 {@code Source: REDACTED}로 본문을 가려주어 새지 않는다.
     * 누군가 {@code INCLUDE_SOURCE_IN_LOCATION}을 켜면 본문이 그대로 흘러나오므로,
     * 고친 내용을 지키는 용도가 아니라 그렇게 바뀌는 것을 막는 용도의 테스트다.
     */
    @Test
    @DisplayName("본문이 깨져도 본문 내용이 로그에 남지 않는다")
    void doesNotLogUnreadableBody(CapturedOutput output) throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"log-leak@moneyif.test","password":"%s" """
                                .formatted(FAKE_PASSWORD)))
                .andExpect(status().isBadRequest());

        assertFalse(output.getAll().contains(FAKE_PASSWORD),
                "읽다 만 본문에 담긴 비밀번호가 로그에 남았다");
    }

    /**
     * 변환에 실패한 값은 원인 예외({@code ConversionFailedException})에 담겨
     * 메시지와 스택트레이스 양쪽으로 흘러나온다. 지금 공개된 엔드포인트 중에는
     * 타입이 있는 파라미터를 받는 곳이 없어 핸들러를 직접 불러 확인한다.
     */
    @Test
    @DisplayName("파라미터 타입이 맞지 않아도 보낸 값이 로그에 남지 않는다")
    void doesNotLogMismatchedParameter(CapturedOutput output) throws Exception {
        MethodParameter parameter = new MethodParameter(
                ValidationLogLeakTest.class.getDeclaredMethod("typedParameter", Long.class), 0);
        ConversionFailedException cause = new ConversionFailedException(
                TypeDescriptor.valueOf(String.class), TypeDescriptor.valueOf(Long.class),
                "zzz-mismatch-5530", new NumberFormatException("For input string"));

        handler.handleMethodArgumentTypeMismatchException(
                new MethodArgumentTypeMismatchException(
                        "zzz-mismatch-5530", Long.class, "recordId", parameter, cause));

        assertFalse(output.getAll().contains("zzz-mismatch-5530"), "보낸 값이 로그에 남았다");
        assertTrue(output.getAll().contains("name=recordId"),
                "원인 파악에 필요한 파라미터 이름까지 사라졌다");
    }

    @SuppressWarnings("unused")
    private void typedParameter(Long recordId) {
    }

    @Test
    @DisplayName("서버 오류는 스택트레이스를 그대로 남긴다")
    void keepsStackTraceForServerError(CapturedOutput output) {
        // 값이 새지 않게 막다가 서버 오류의 원인까지 지워버리면 안 된다.
        // 핸들러를 직접 불러야 한다. 테스트가 로그를 찍으면 핸들러를 고쳐도 통과한다.
        handler.handleException(new IllegalStateException("zzz-server-error-6610"));

        assertTrue(output.getAll().contains("java.lang.IllegalStateException: zzz-server-error-6610"),
                "서버 오류의 예외 종류가 남지 않는다");
        assertTrue(output.getAll().contains("at com.umc.moneyif.global.exception.ValidationLogLeakTest"),
                "서버 오류의 스택트레이스가 남지 않는다");
    }
}
