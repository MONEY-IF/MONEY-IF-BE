package com.umc.moneyif.domain.savings.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.savings.dto.SavingsRecordCreateResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordCancelResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordPreviewResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.service.SavingsRecordService;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.exception.GlobalExceptionHandler;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class SavingsRecordControllerTest {

    private final SavingsRecordService service = mock(SavingsRecordService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new SavingsRecordController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returnsPreviewFieldsWithHttp200AndExistingSuccessEnvelope() throws Exception {
        when(service.preview(eq(1L), any())).thenReturn(new SavingsRecordPreviewResponse(
                10L, LocalDate.of(2026, 12, 26), LocalDate.of(2027, 1, 25),
                300000L, 150000L, 250000L, new BigDecimal("50.00"),
                new BigDecimal("83.33"), 20, 50000L));

        mvc.perform(post("/api/savings/records/preview")
                        .requestAttr("memberId", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":100000,"savedOn":"2026-12-28"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("GLOBAL_200"))
                .andExpect(jsonPath("$.httpStatus").value(200))
                .andExpect(jsonPath("$.message").value("호출에 성공하였습니다."))
                .andExpect(jsonPath("$.data.periodStartDate").value("2026-12-26"))
                .andExpect(jsonPath("$.data.savedAmountAfter").value(250000))
                .andExpect(jsonPath("$.data.expectedRewardAcorn").value(20))
                .andExpect(jsonPath("$.data.amountToNextReward").value(50000))
                .andExpect(jsonPath("$.data.recordId").doesNotExist());

        verify(service).preview(1L, new SavingsRecordRequest(100000L, LocalDate.of(2026, 12, 28)));
    }

    @Test
    void rejectsZeroAmount() throws Exception {
        mvc.perform(post("/api/savings/records/preview")
                        .requestAttr("memberId", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":0,"savedOn":"2026-12-28"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsInvalidDateFormat() throws Exception {
        mvc.perform(post("/api/savings/records/preview")
                        .requestAttr("memberId", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":100000,"savedOn":"2026-02-30"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void missingMemberAttributeUsesExistingUnauthorizedResponse() throws Exception {
        when(service.preview(eq(null), any()))
                .thenThrow(new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));

        mvc.perform(post("/api/savings/records/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":100000,"savedOn":"2026-12-28"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GLOBAL_401"));
    }

    @Test
    void returnsCreatedRecordAndRewardFieldsWithHttp201() throws Exception {
        when(service.create(eq(1L), any())).thenReturn(new SavingsRecordCreateResponse(
                100L, 10L, 100000L, LocalDate.of(2026, 12, 28), 100000L,
                new BigDecimal("33.33"), 20, 0, 20L, false));

        mvc.perform(post("/api/savings/records")
                        .requestAttr("memberId", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":100000,"savedOn":"2026-12-28"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("GLOBAL_201"))
                .andExpect(jsonPath("$.httpStatus").value(201))
                .andExpect(jsonPath("$.message").value("생성에 성공하였습니다."))
                .andExpect(jsonPath("$.data.recordId").value(100))
                .andExpect(jsonPath("$.data.periodId").value(10))
                .andExpect(jsonPath("$.data.amount").value(100000))
                .andExpect(jsonPath("$.data.savedOn").value("2026-12-28"))
                .andExpect(jsonPath("$.data.savedAmount").value(100000))
                .andExpect(jsonPath("$.data.achievementRate").value(33.33))
                .andExpect(jsonPath("$.data.milestoneRewardAcorn").value(20))
                .andExpect(jsonPath("$.data.guideRewardAcorn").value(0))
                .andExpect(jsonPath("$.data.acornBalance").value(20))
                .andExpect(jsonPath("$.data.guideCompleted").value(false))
                .andExpect(jsonPath("$.data.weeklyRewardAcorn").doesNotExist());

        verify(service).create(1L, new SavingsRecordRequest(100000L, LocalDate.of(2026, 12, 28)));
        verify(service, never()).preview(any(), any());
    }

    @Test
    void rejectsInvalidRegistrationBeforeCallingService() throws Exception {
        mvc.perform(post("/api/savings/records")
                        .requestAttr("memberId", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":0,"savedOn":"2026-12-28"}
                                """))
                .andExpect(status().isBadRequest());

        verify(service, never()).create(any(), any());
    }

    @Test
    void registrationWithoutMemberAttributeReturnsUnauthorized() throws Exception {
        when(service.create(eq(null), any()))
                .thenThrow(new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));

        mvc.perform(post("/api/savings/records")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"amount":100000,"savedOn":"2026-12-28"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GLOBAL_401"));
    }

    @Test
    void cancelsRecordAndReturnsHttp200WithBalanceUnchanged() throws Exception {
        when(service.cancel(1L, 100L)).thenReturn(new SavingsRecordCancelResponse(
                100L, 10L, 0L, new BigDecimal("0.00"), 20L));

        mvc.perform(delete("/api/savings/records/100").requestAttr("memberId", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSuccess").value(true))
                .andExpect(jsonPath("$.code").value("GLOBAL_200"))
                .andExpect(jsonPath("$.httpStatus").value(200))
                .andExpect(jsonPath("$.message").value("호출에 성공하였습니다."))
                .andExpect(jsonPath("$.data.recordId").value(100))
                .andExpect(jsonPath("$.data.periodId").value(10))
                .andExpect(jsonPath("$.data.savedAmount").value(0))
                .andExpect(jsonPath("$.data.achievementRate").value(0.00))
                .andExpect(jsonPath("$.data.acornBalance").value(20));

        verify(service).cancel(1L, 100L);
    }

    @Test
    void rejectsInvalidCancellationPathBeforeCallingService() throws Exception {
        mvc.perform(delete("/api/savings/records/0").requestAttr("memberId", 1L))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/savings/records/abc").requestAttr("memberId", 1L))
                .andExpect(status().isBadRequest());

        verify(service, never()).cancel(any(), any());
    }

    @Test
    void cancellationWithoutMemberAttributeReturnsUnauthorized() throws Exception {
        when(service.cancel(null, 100L))
                .thenThrow(new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));

        mvc.perform(delete("/api/savings/records/100"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("GLOBAL_401"));
    }

    @Test
    void cancellingOtherMembersRecordReturnsForbidden() throws Exception {
        when(service.cancel(1L, 100L))
                .thenThrow(new BaseException(ErrorResponseCode.ACCESS_DENIED_REQUEST));

        mvc.perform(delete("/api/savings/records/100").requestAttr("memberId", 1L))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GLOBAL_403"));
    }

    @Test
    void settledPeriodCancellationReturnsDomainError() throws Exception {
        when(service.cancel(1L, 100L))
                .thenThrow(new BaseException(SavingsErrorCode.PERIOD_ALREADY_SETTLED));

        mvc.perform(delete("/api/savings/records/100").requestAttr("memberId", 1L))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("SAVINGS_400_1"));
    }
}
