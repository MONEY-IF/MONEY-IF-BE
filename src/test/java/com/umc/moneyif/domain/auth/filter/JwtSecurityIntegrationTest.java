package com.umc.moneyif.domain.auth.filter;

import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

/**
 * 필터가 실제 시큐리티 체인 안에서 어떻게 동작하는지 확인한다.
 *
 * <p>검증용 엔드포인트를 테스트 안에서만 하나 띄운다. 기존 API를 쓰면 업무 로직
 * 때문에 "필터가 통과시켰는지"가 가려진다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class JwtSecurityIntegrationTest {

    private static final long MEMBER_ID = 777L;
    private static final String PROTECTED_URL = "/test-only/me";

    @RestController
    static class ProbeController {
        /** 필터가 넣어준 memberId를 그대로 돌려준다. */
        @GetMapping(PROTECTED_URL)
        String me(@RequestAttribute(name = "memberId", required = false) Long memberId) {
            return String.valueOf(memberId);
        }
    }

    @TestConfiguration
    static class ProbeConfig {
        @Bean
        ProbeController probeController() {
            return new ProbeController();
        }
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtProvider jwtProvider;

    private String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    @DisplayName("유효한 액세스 토큰이면 컨트롤러가 memberId를 받는다")
    void passesMemberIdToController() throws Exception {
        mockMvc.perform(get(PROTECTED_URL)
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtProvider.issueAccessToken(MEMBER_ID))))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    String body = result.getResponse().getContentAsString();
                    if (!String.valueOf(MEMBER_ID).equals(body)) {
                        throw new AssertionError("memberId가 전달되지 않았다. 본문: " + body);
                    }
                });
    }

    @Test
    @DisplayName("토큰 없이 보호된 API를 부르면 401과 기존 에러 포맷이 나간다")
    void rejectsMissingToken() throws Exception {
        mockMvc.perform(get(PROTECTED_URL))
                .andExpect(status().isUnauthorized())
                .andExpect(content -> {
                    String type = content.getResponse().getContentType();
                    if (type == null || !type.startsWith(MediaType.APPLICATION_JSON_VALUE)) {
                        throw new AssertionError("JSON이 아니라 " + type + "이 나갔다");
                    }
                })
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("AUTH_401_5"))
                .andExpect(jsonPath("$.httpStatus").value(HttpServletResponse.SC_UNAUTHORIZED))
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    @DisplayName("위조된 토큰은 AUTH_401_2로 거절한다")
    void rejectsTamperedToken() throws Exception {
        mockMvc.perform(get(PROTECTED_URL)
                        .header(HttpHeaders.AUTHORIZATION, bearer("not.a.real.token")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_2"));
    }

    @Test
    @DisplayName("리프레시 토큰을 액세스 토큰 자리에 넣으면 AUTH_401_3으로 거절한다")
    void rejectsRefreshTokenInAccessSlot() throws Exception {
        mockMvc.perform(get(PROTECTED_URL)
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtProvider.issueRefreshToken(MEMBER_ID))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_3"));
    }

    @Test
    @DisplayName("공개 경로는 토큰 없이 들어간다")
    void allowsPublicPathWithoutToken() throws Exception {
        // 로그인 실패(401 AUTH_401_4)가 나더라도, 필터가 막은 게 아니라
        // 컨트롤러까지 갔다는 뜻이다.
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "nobody@moneyif.test", "password": "whatever"}
                                """))
                .andExpect(jsonPath("$.code").value("AUTH_401_4"));
    }

    @Test
    @DisplayName("공개 경로는 만료된 토큰을 들고 와도 막히지 않는다")
    void allowsPublicPathWithStaleToken() throws Exception {
        // 프론트가 공통 인터셉터로 모든 요청에 토큰을 붙이는 경우를 대비한 것이다.
        // 여기서 막히면 만료된 토큰을 가진 사용자가 로그인조차 못 하게 된다.
        mockMvc.perform(post("/api/auth/login")
                        .header(HttpHeaders.AUTHORIZATION, bearer("expired.garbage.token"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "nobody@moneyif.test", "password": "whatever"}
                                """))
                .andExpect(jsonPath("$.code").value("AUTH_401_4"));
    }

    @Test
    @DisplayName("기존 저축 API도 토큰 없이는 막히고, 토큰이 있으면 통과한다")
    void protectsExistingSavingsApi() throws Exception {
        String body = """
                {"amount": 10000, "savedOn": "2026-12-28"}
                """;

        mockMvc.perform(post("/api/savings/records/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_5"));

        // 토큰이 있으면 필터를 지나 서비스까지 간다. 저축 설정이 없는 회원이라
        // 성공하지는 않지만, 더 이상 AUTH_401_5로 막히지는 않아야 한다.
        mockMvc.perform(post("/api/savings/records/preview")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(jwtProvider.issueAccessToken(MEMBER_ID)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(jsonPath("$.code").value(not("AUTH_401_5")));
    }

    @Test
    @DisplayName("CORS 사전 요청은 토큰 없이 통과한다")
    void allowsCorsPreflight() throws Exception {
        mockMvc.perform(options(PROTECTED_URL)
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET"))
                .andExpect(status().isOk());
    }
}
