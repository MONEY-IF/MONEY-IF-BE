package com.umc.moneyif.domain.savings.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementResponse;
import com.umc.moneyif.domain.savings.service.SavingsSettlementExecutionService;
import com.umc.moneyif.domain.savings.service.SavingsSettlementService;
import com.umc.moneyif.domain.moa.entity.GrowthStage;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SavingsSettlementControllerIntegrationTest {

    private static final String URL = "/api/savings/settlements/pending";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private SavingsSettlementService service;

    @MockitoBean
    private SavingsSettlementExecutionService executionService;

    @Test
    void settlesWithoutBodyUsingTokenMemberAndReturnsCreatedEnvelope() throws Exception {
        when(executionService.settleAll(1L)).thenReturn(settlementResponse(3));

        mvc.perform(post("/api/savings/settlements")
                        .header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("GLOBAL_201"))
                .andExpect(jsonPath("$.httpStatus").value(201))
                .andExpect(jsonPath("$.data.settledCount").value(3))
                .andExpect(jsonPath("$.data.settlementId").value(3))
                .andExpect(jsonPath("$.data.periodId").value(3))
                .andExpect(jsonPath("$.data.periodStartDate").value("2026-12-26"))
                .andExpect(jsonPath("$.data.periodEndDate").value("2027-01-25"))
                .andExpect(jsonPath("$.data.targetAmount").value(300000))
                .andExpect(jsonPath("$.data.savedAmount").value(330000))
                .andExpect(jsonPath("$.data.achievementRate").value(100))
                .andExpect(jsonPath("$.data.experienceAmount").value(200))
                .andExpect(jsonPath("$.data.totalExperience").value(200))
                .andExpect(jsonPath("$.data.statusBefore").value("HEALTHY"))
                .andExpect(jsonPath("$.data.statusAfter").value("HEALTHY"))
                .andExpect(jsonPath("$.data.growthStageBefore").value("BABY"))
                .andExpect(jsonPath("$.data.growthStageAfter").value("CHILD"))
                .andExpect(jsonPath("$.data.hasGrown").value(true))
                .andExpect(jsonPath("$.data.isFirstSettlement").value(true))
                .andExpect(jsonPath("$.data.firstSettlement").doesNotExist())
                .andExpect(jsonPath("$.data.achievementRewardAcorn").value(30))
                .andExpect(jsonPath("$.data.excessRewardAcorn").value(5))
                .andExpect(jsonPath("$.data.acornBalance").value(115))
                .andExpect(jsonPath("$.data.settledAt").value("2027-01-26 09:00:00"))
                .andExpect(jsonPath("$.data.experienceToNextStage").value(100))
                .andExpect(jsonPath("$.data.hasMorePendingSettlements").doesNotExist());

        verify(executionService).settleAll(1L);
        verifyNoInteractions(service);
    }

    @Test
    void returnsOkWithExplicitNullPeriodFieldsWhenNothingSettled() throws Exception {
        when(executionService.settleAll(1L)).thenReturn(settlementResponse(0));
        mvc.perform(post("/api/savings/settlements")
                        .header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("GLOBAL_200"))
                .andExpect(jsonPath("$.httpStatus").value(200))
                .andExpect(jsonPath("$.data.settledCount").value(0))
                .andExpect(jsonPath("$.data.settlementId").value(nullValue()))
                .andExpect(jsonPath("$.data.periodId").value(nullValue()))
                .andExpect(jsonPath("$.data.periodStartDate").value(nullValue()))
                .andExpect(jsonPath("$.data.periodEndDate").value(nullValue()))
                .andExpect(jsonPath("$.data.targetAmount").value(nullValue()))
                .andExpect(jsonPath("$.data.savedAmount").value(nullValue()))
                .andExpect(jsonPath("$.data.achievementRate").value(nullValue()))
                .andExpect(jsonPath("$.data.settledAt").value(nullValue()))
                .andExpect(jsonPath("$.data.experienceAmount").value(0))
                .andExpect(jsonPath("$.data.isFirstSettlement").value(false))
                .andExpect(jsonPath("$.data.hasGrown").value(false));
    }

    @Test
    void rejectsPostWithoutValidAccessTokenBeforeExecutionService() throws Exception {
        mvc.perform(post("/api/savings/settlements"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/savings/settlements")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/savings/settlements")
                        .header(HttpHeaders.AUTHORIZATION,
                                "Bearer " + jwtProvider.issueRefreshToken(1L)))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(executionService);
    }

    @Test
    void propagatesExecutionFailureThroughExistingGlobalResponse() throws Exception {
        when(executionService.settleAll(1L)).thenThrow(new BaseException(ErrorResponseCode.SERVER_ERROR));
        mvc.perform(post("/api/savings/settlements")
                        .header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value(ErrorResponseCode.SERVER_ERROR.getCode()));
    }

    private SavingsSettlementResponse settlementResponse(int count) {
        boolean settled = count > 0;
        return new SavingsSettlementResponse(count, settled ? 3L : null, settled ? 3L : null,
                settled ? LocalDate.of(2026, 12, 26) : null,
                settled ? LocalDate.of(2027, 1, 25) : null,
                settled ? 300000L : null, settled ? 330000L : null,
                settled ? new BigDecimal("100") : null,
                settled ? new BigDecimal("200") : BigDecimal.ZERO, new BigDecimal("200"),
                MoaStatus.HEALTHY, MoaStatus.HEALTHY,
                settled ? GrowthStage.BABY : GrowthStage.CHILD, GrowthStage.CHILD,
                settled, settled, settled ? 30 : 0, settled ? 5 : 0, 115L,
                settled ? LocalDateTime.of(2027, 1, 26, 9, 0) : null, new BigDecimal("100"));
    }

    @Test
    void passesTokenMemberIdToServiceAndReturnsPendingResponse() throws Exception {
        var period = new SavingsSettlementPendingResponse.Period(
                10L, LocalDate.of(2026, 12, 26), LocalDate.of(2027, 1, 25),
                300000L, 250000L, new BigDecimal("83"));
        when(service.pending(1L)).thenReturn(new SavingsSettlementPendingResponse(period));

        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("GLOBAL_200"))
                .andExpect(jsonPath("$.httpStatus").value(200))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.data.hasPendingSettlement").doesNotExist())
                .andExpect(jsonPath("$.data.pendingCount").doesNotExist())
                .andExpect(jsonPath("$.data.period.periodId").value(10))
                .andExpect(jsonPath("$.data.period.periodStartDate").value("2026-12-26"))
                .andExpect(jsonPath("$.data.period.periodEndDate").value("2027-01-25"))
                .andExpect(jsonPath("$.data.period.targetAmount").value(300000))
                .andExpect(jsonPath("$.data.period.savedAmount").value(250000))
                .andExpect(jsonPath("$.data.period.achievementRate").value(83))
                .andExpect(jsonPath("$.data.period.records").doesNotExist())
                .andExpect(jsonPath("$.data.period.isFirstSettlement").doesNotExist());

        verify(service).pending(1L);
    }

    @Test
    void returns200AndNullPeriodWhenNoPendingSettlement() throws Exception {
        when(service.pending(2L)).thenReturn(SavingsSettlementPendingResponse.empty());

        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, accessToken(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPendingSettlement").doesNotExist())
                .andExpect(jsonPath("$.data.pendingCount").doesNotExist())
                .andExpect(jsonPath("$.data.period").value(nullValue()));

        verify(service).pending(2L);
    }

    @Test
    void rejectsMissingTokenBeforeService() throws Exception {
        mvc.perform(post(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("AUTH_401_5"));

        verifyNoInteractions(service);
    }

    @Test
    void returnsOnlyNullPeriodWhenNoPopupTargetExists() throws Exception {
        when(service.pending(1L)).thenReturn(SavingsSettlementPendingResponse.empty());

        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPendingSettlement").doesNotExist())
                .andExpect(jsonPath("$.data.pendingCount").doesNotExist())
                .andExpect(jsonPath("$.data.period").value(nullValue()));

        verify(service).pending(1L);
    }

    @Test
    void rejectsInvalidTokenBeforeService() throws Exception {
        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, "Bearer not.a.real.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_2"));

        verifyNoInteractions(service);
    }

    @Test
    void rejectsRefreshTokenBeforeService() throws Exception {
        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwtProvider.issueRefreshToken(1L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_3"));

        verifyNoInteractions(service);
    }

    @Test
    void returnsGlobalUnauthorizedWhenServiceRejectsUnknownMember() throws Exception {
        when(service.pending(3L)).thenThrow(new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));

        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, accessToken(3L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorResponseCode.UNAUTHORIZED_REQUEST.getCode()));
    }

    @Test
    void oldGetMethodDoesNotPreparePeriods() throws Exception {
        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isMethodNotAllowed());
        verifyNoInteractions(service);
    }

    @Test
    void preparationFailureUsesGlobalErrorResponse() throws Exception {
        when(service.pending(1L)).thenThrow(new BaseException(ErrorResponseCode.SERVER_ERROR));
        mvc.perform(post(URL).header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(ErrorResponseCode.SERVER_ERROR.getCode()));
    }

    private String accessToken(Long memberId) {
        return "Bearer " + jwtProvider.issueAccessToken(memberId);
    }
}
