package com.umc.moneyif.domain.finance.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.member.entity.Member;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 인증부터 DB까지 실제 요청으로 확인한다. 저장한 데이터는 테스트가 끝나면 롤백한다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FinanceControllerIntegrationTest {

    @Autowired private MockMvc mvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private EntityManager entityManager;
    @Autowired private Clock clock;

    private Member member;
    private String token;

    @BeforeEach
    void setUp() {
        member = Member.createLocal(null, "hash", "모아");
        entityManager.persist(member);
        entityManager.flush();
        token = "Bearer " + jwtProvider.issueAccessToken(member.getMemberId());
    }

    @Test
    @DisplayName("처음 들어온 회원도 200과 빈 값을 받는다")
    void getsEmptyFinance() throws Exception {
        mvc.perform(get("/api/finance").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("GLOBAL_200"))
                .andExpect(jsonPath("$.data.profile.balance").value(nullValue()))
                .andExpect(jsonPath("$.data.profile.floorAmount").value(0))
                .andExpect(jsonPath("$.data.readyToJudge").value(false))
                .andExpect(jsonPath("$.data.missingFields.length()").value(2))
                .andExpect(jsonPath("$.data.incomes").isEmpty())
                .andExpect(jsonPath("$.data.savingPlan").value(nullValue()));
    }

    @Test
    @DisplayName("저장한 값이 바로 조회된다")
    void updatesThenGets() throws Exception {
        entityManager.persist(Income.builder().member(member).dayOfMonth(10).primary(true).build());
        String today = LocalDate.now(clock).toString();

        update("{\"balance\": 1000000000, \"dailyLivingCost\": 10000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.balance").value(1_000_000_000))
                .andExpect(jsonPath("$.data.balanceEnteredOn").value(today))
                .andExpect(jsonPath("$.data.balanceAgeDays").value(0))
                .andExpect(jsonPath("$.data.floorAmount").value(0));

        mvc.perform(get("/api/finance").header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(jsonPath("$.data.profile.balance").value(1_000_000_000))
                .andExpect(jsonPath("$.data.readyToJudge").value(true))
                .andExpect(jsonPath("$.data.incomes[0].isPrimary").value(true))
                .andExpect(jsonPath("$.data.incomes[0].primary").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"balance\": 1000000001}", "{\"balance\": -1000000001}",
            "{\"dailyLivingCost\": -1}", "{\"dailyLivingCost\": 1000000001}",
            "{\"floorAmount\": -1}", "{\"floorAmount\": 1000000001}",
            "{\"balance\": \"만원\"}", ""})
    @DisplayName("범위를 벗어난 금액과 숫자가 아닌 값은 400 오류가 난다")
    void rejectsInvalidValues(String body) throws Exception {
        update(body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("GLOBAL_400_2"));
    }

    @Test
    @DisplayName("토큰이 없으면 401 오류가 난다")
    void rejectsMissingToken() throws Exception {
        mvc.perform(get("/api/finance")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/finance/profile").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isUnauthorized());
    }

    private ResultActions update(String body) throws Exception {
        return mvc.perform(patch("/api/finance/profile").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }
}
