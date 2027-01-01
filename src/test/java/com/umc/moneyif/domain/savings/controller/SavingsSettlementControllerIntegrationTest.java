package com.umc.moneyif.domain.savings.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.service.SavingsSettlementService;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.time.LocalDate;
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

    @Test
    void passesTokenMemberIdToServiceAndReturnsPendingResponse() throws Exception {
        var period = new SavingsSettlementPendingResponse.Period(
                10L, LocalDate.of(2026, 12, 26), LocalDate.of(2027, 1, 25),
                300000L, 250000L, new BigDecimal("83"));
        when(service.pending(1L)).thenReturn(new SavingsSettlementPendingResponse(true, period));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("GLOBAL_200"))
                .andExpect(jsonPath("$.httpStatus").value(200))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.message").exists())
                .andExpect(jsonPath("$.data.hasPendingSettlement").value(true))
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

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, accessToken(2L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPendingSettlement").value(false))
                .andExpect(jsonPath("$.data.pendingCount").doesNotExist())
                .andExpect(jsonPath("$.data.period").value(nullValue()));

        verify(service).pending(2L);
    }

    @Test
    void rejectsMissingTokenBeforeService() throws Exception {
        mvc.perform(get(URL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("AUTH_401_5"));

        verifyNoInteractions(service);
    }

    @Test
    void returnsPendingFlagWithNullPeriodWhenNoPopupTargetExists() throws Exception {
        when(service.pending(1L)).thenReturn(new SavingsSettlementPendingResponse(true, null));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, accessToken(1L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasPendingSettlement").value(true))
                .andExpect(jsonPath("$.data.pendingCount").doesNotExist())
                .andExpect(jsonPath("$.data.period").value(nullValue()));

        verify(service).pending(1L);
    }

    @Test
    void rejectsInvalidTokenBeforeService() throws Exception {
        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, "Bearer not.a.real.token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_2"));

        verifyNoInteractions(service);
    }

    @Test
    void rejectsRefreshTokenBeforeService() throws Exception {
        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwtProvider.issueRefreshToken(1L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_401_3"));

        verifyNoInteractions(service);
    }

    @Test
    void returnsGlobalUnauthorizedWhenServiceRejectsUnknownMember() throws Exception {
        when(service.pending(3L)).thenThrow(new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));

        mvc.perform(get(URL).header(HttpHeaders.AUTHORIZATION, accessToken(3L)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorResponseCode.UNAUTHORIZED_REQUEST.getCode()));
    }

    private String accessToken(Long memberId) {
        return "Bearer " + jwtProvider.issueAccessToken(memberId);
    }
}
