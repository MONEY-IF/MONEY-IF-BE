package com.umc.moneyif.domain.auth.controller;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** 가입을 HTTP부터 DB까지 한 번에 확인한다. 실제 DB에 붙는다. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class SignupApiTest {

    private static final String URL = "/api/auth/signup";
    private static final String EMAIL = "signup-test@moneyif.test";
    private static final String PASSWORD = "moneyif2027";
    private static final String OTHER_EMAIL = "signup-other@moneyif.test";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private MemberRepository memberRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private Clock clock;
    @Autowired private JwtProvider jwtProvider;

    /** 인증번호 확인 응답으로 받았을 증명값. 인증 기록을 넣을 때 그 행의 ID로 만든다. */
    private String proof;

    @BeforeEach
    @AfterEach
    void clean() {
        for (String table : List.of("refresh_token", "member_agreement", "moa", "guide_progress")) {
            jdbcTemplate.update("delete from " + table
                    + " where member_id in (select member_id from member where email = ?)", EMAIL);
        }
        jdbcTemplate.update("delete from member where email = ?", EMAIL);
        jdbcTemplate.update("delete from email_verification where email in (?, ?)", EMAIL, OTHER_EMAIL);
    }

    /**
     * 인증을 마친 기록을 남기고, 그 인증에 대한 증명값을 만든다. 인증번호 발송·확인은 따로
     * 테스트하므로 결과만 넣는다.
     */
    private String verifiedAt(String email, LocalDateTime verifiedAt) {
        jdbcTemplate.update("""
                insert into email_verification
                    (email, code, purpose, attempt_count, expires_at, verified_at, created_at, updated_at)
                values (?, '123456', 'SIGNUP', 0, ?, ?, ?, ?)
                """, email, verifiedAt.plusMinutes(5), verifiedAt, verifiedAt, verifiedAt);
        Long id = jdbcTemplate.queryForObject(
                "select max(email_verification_id) from email_verification where email = ?",
                Long.class, email);
        return jwtProvider.issueVerificationToken(id, Duration.ofMinutes(30));
    }

    private void verifiedAt(LocalDateTime verifiedAt) {
        proof = verifiedAt(EMAIL, verifiedAt);
    }

    private void verifiedJustNow() {
        verifiedAt(LocalDateTime.now(clock).minusMinutes(1));
    }

    private static String body(String email, String token, String password, boolean age14,
            boolean service, boolean privacy, boolean notification) {
        String tokenJson = token == null ? "null" : "\"" + token + "\"";
        return """
                {"email":"%s","verificationToken":%s,"password":"%s","agreements":[
                  {"termsType":"AGE_14","isAgreed":%s},
                  {"termsType":"SERVICE","isAgreed":%s},
                  {"termsType":"PRIVACY","isAgreed":%s},
                  {"termsType":"NOTIFICATION","isAgreed":%s}]}
                """.formatted(email, tokenJson, password, age14, service, privacy, notification);
    }

    private String body(String email, String password, boolean age14, boolean service,
            boolean privacy, boolean notification) {
        return body(email, proof, password, age14, service, privacy, notification);
    }

    private String body(String password) {
        return body(EMAIL, password, true, true, true, false);
    }

    private String bodyWithProof(String token) {
        return body(EMAIL, token, PASSWORD, true, true, true, false);
    }

    private ResultActions signup(String json) throws Exception {
        return mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long memberCount() {
        return jdbcTemplate.queryForObject(
                "select count(*) from member where email = ?", Long.class, EMAIL);
    }

    @Test
    @DisplayName("가입하면 다섯 테이블에 행이 생기고, 액세스 토큰은 본문으로 리프레시 토큰은 쿠키로 온다")
    void signsUp() throws Exception {
        verifiedJustNow();

        // 대소문자와 공백이 섞여도 로그인과 같은 이메일로 저장돼야 한다.
        signup(body("  Signup-Test@MoneyIF.test ", PASSWORD, true, true, true, false))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.accessTokenExpiresIn").value(1800))
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.isTermsCompleted").doesNotExist())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        org.hamcrest.Matchers.containsString("HttpOnly")));

        Member member = memberRepository.findByEmail(EMAIL).orElseThrow();
        Long id = member.getMemberId();
        Map<String, Object> moa = jdbcTemplate.queryForMap(
                "select status, total_experience, acorn_balance from moa where member_id = ?", id);
        Map<String, Object> guide = jdbcTemplate.queryForMap("""
                select first_saving_completed_at, first_consultation_completed_at
                from guide_progress where member_id = ?""", id);
        Map<String, Object> notification = jdbcTemplate.queryForMap("""
                select is_agreed, agreed_at from member_agreement
                where member_id = ? and terms_type = 'NOTIFICATION'""", id);

        assertAll(
                () -> assertEquals("LOCAL", member.getProvider().name()),
                () -> assertNull(member.getNickname(), "가입에서는 닉네임을 받지 않는다"),
                () -> assertTrue(passwordEncoder.matches(PASSWORD, member.getPassword()), "BCrypt 해시"),
                () -> assertEquals("HEALTHY", moa.get("status")),
                () -> assertEquals(0, ((java.math.BigDecimal) moa.get("total_experience")).signum()),
                () -> assertEquals(0L, ((Number) moa.get("acorn_balance")).longValue()),
                () -> assertNull(guide.get("first_saving_completed_at")),
                () -> assertNull(guide.get("first_consultation_completed_at")),
                () -> assertEquals(4, jdbcTemplate.queryForObject(
                        "select count(*) from member_agreement where member_id = ?", Integer.class, id)),
                () -> assertEquals(3, jdbcTemplate.queryForObject("""
                        select count(*) from member_agreement
                        where member_id = ? and is_agreed = true and agreed_at is not null""",
                        Integer.class, id)),
                () -> assertFalse((Boolean) notification.get("is_agreed"), "거절한 선택 약관도 남는다"),
                () -> assertNull(notification.get("agreed_at")),
                () -> assertEquals(1, jdbcTemplate.queryForObject(
                        "select count(*) from refresh_token where member_id = ?", Integer.class, id)));
    }

    @Test
    @DisplayName("72바이트 비밀번호는 BCrypt가 받으므로 가입된다")
    void acceptsPasswordOfExactly72Bytes() throws Exception {
        verifiedJustNow();
        String password = "a1" + "가".repeat(23) + "b".repeat(1); // 2 + 69 + 1 = 72바이트

        signup(body(password)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("72바이트를 넘는 비밀번호는 500이 아니라 400이고, 문구만 나간다")
    void rejectsPasswordOver72Bytes(CapturedOutput output) throws Exception {
        verifiedJustNow();
        String password = "a1zzzsecret" + "가".repeat(25);

        signup(body(password))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("비밀번호가 너무 깁니다."));

        assertEquals(0, memberCount());
        assertFalse(output.getAll().contains("zzzsecret"), "비밀번호가 로그에 남았다");
    }

    @Test
    @DisplayName("규칙에 맞지 않는 비밀번호는 길이 초과와 다른 문구로 400이다")
    void rejectsWeakPassword() throws Exception {
        verifiedJustNow();
        String rule = "비밀번호는 8자 이상이며 영문과 숫자를 포함해야 합니다.";

        for (String weak : List.of("abc123", "abcdefgh", "12345678", "가나다라마바사아1")) {
            signup(body(weak))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(rule));
        }
        signup(body(""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("비밀번호는 필수입니다."));
        assertEquals(0, memberCount());
    }

    @Test
    @DisplayName("약관이 4개가 아니거나 같은 약관이 두 번 오면 400이다")
    void rejectsIncompleteAgreements() throws Exception {
        verifiedJustNow();
        String message = "약관 4개 항목을 한 번씩 모두 보내주세요.";

        String missing = """
                {"email":"%s","password":"%s","agreements":[
                  {"termsType":"AGE_14","isAgreed":true},
                  {"termsType":"SERVICE","isAgreed":true},
                  {"termsType":"PRIVACY","isAgreed":true}]}""".formatted(EMAIL, PASSWORD);
        String duplicated = """
                {"email":"%s","password":"%s","agreements":[
                  {"termsType":"AGE_14","isAgreed":true},
                  {"termsType":"SERVICE","isAgreed":true},
                  {"termsType":"PRIVACY","isAgreed":true},
                  {"termsType":"PRIVACY","isAgreed":true}]}""".formatted(EMAIL, PASSWORD);
        String absent = """
                {"email":"%s","password":"%s"}""".formatted(EMAIL, PASSWORD);

        for (String json : List.of(missing, duplicated, absent)) {
            signup(json)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(message));
        }
        assertEquals(0, memberCount());
    }

    @Test
    @DisplayName("필수 약관을 하나라도 거절하면 AUTH_400_6이고 아무 행도 남지 않는다")
    void rejectsWhenRequiredTermsNotAgreed() throws Exception {
        verifiedJustNow();

        signup(body(EMAIL, PASSWORD, true, true, false, true))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_400_6"));

        // 약관 검사는 회원을 만든 뒤에 돌지만, 실패하면 회원까지 롤백돼야 한다.
        // 모아·가이드는 회원 FK가 있어 회원이 없으면 남을 수 없다.
        assertEquals(0, memberCount());
    }

    @Test
    @DisplayName("인증을 받지 않았거나 인증한 지 30분이 지났으면 AUTH_400_5다")
    void rejectsUnverifiedEmail() throws Exception {
        signup(body(PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_400_5"));

        verifiedAt(LocalDateTime.now(clock).minusMinutes(31));
        signup(body(PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_400_5"));

        // 인증 뒤에 번호를 다시 받았다면 가장 최근 번호는 인증 전이다.
        clean();
        verifiedJustNow();
        LocalDateTime now = LocalDateTime.now(clock);
        jdbcTemplate.update("""
                insert into email_verification
                    (email, code, purpose, attempt_count, expires_at, created_at, updated_at)
                values (?, '654321', 'SIGNUP', 0, ?, ?, ?)
                """, EMAIL, now.plusMinutes(5), now, now);
        signup(body(PASSWORD))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AUTH_400_5"));

        assertEquals(0, memberCount());
    }

    @Test
    @DisplayName("A가 인증한 이메일로 인증번호를 모르는 B가 가입하려 하면 AUTH_400_5이고, A는 가입된다")
    void rejectsSignupWithoutOwnVerification() throws Exception {
        verifiedJustNow();
        String proofOfA = proof;
        // B는 자기 이메일을 인증해서 정상적인 증명값을 갖고 있다. 하지만 A의 이메일 인증은 아니다.
        String proofOfOtherEmail = verifiedAt(OTHER_EMAIL, LocalDateTime.now(clock).minusMinutes(1));

        for (String stolen : new String[]{null, "", "not-a-jwt", proofOfOtherEmail,
                jwtProvider.issueAccessToken(1L)}) {
            signup(bodyWithProof(stolen))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("AUTH_400_5"));
        }
        assertEquals(0, memberCount());

        signup(bodyWithProof(proofOfA)).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("이메일로 가입된 이메일은 AUTH_409_1, 카카오로 가입된 이메일은 AUTH_409_2다")
    void rejectsRegisteredEmail() throws Exception {
        verifiedJustNow();

        memberRepository.save(Member.createLocal(EMAIL, passwordEncoder.encode(PASSWORD), null));
        signup(body(PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH_409_1"));

        jdbcTemplate.update("delete from member where email = ?", EMAIL);
        memberRepository.save(Member.createKakao("kakao-signup-test", EMAIL, null));
        signup(body(PASSWORD))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH_409_2"));
    }

    @Test
    @DisplayName("같은 이메일로 동시에 가입하면 500 없이 한 건만 성공하고 나머지는 AUTH_409_1이다")
    void allowsOnlyOneOfConcurrentSignups() throws Exception {
        verifiedJustNow();
        int threads = 5;

        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<String> outcomes = new CopyOnWriteArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        var response = signup(body(PASSWORD)).andReturn().getResponse();
                        String content = response.getContentAsString();
                        outcomes.add(response.getStatus() == 201 ? "201"
                                : response.getStatus() + " " + content.replaceAll(
                                        "(?s).*\"code\":\"([^\"]+)\".*", "$1"));
                    } catch (Throwable t) {
                        outcomes.add(t.toString());
                    }
                });
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        Map<String, Long> histogram = new TreeMap<>();
        outcomes.forEach(o -> histogram.merge(o, 1L, Long::sum));
        assertEquals(Map.of("201", 1L, "409 AUTH_409_1", (long) threads - 1), histogram);
        assertEquals(1, memberCount());
        assertNotNull(memberRepository.findByEmail(EMAIL).orElseThrow().getPassword());
    }
}
