package com.umc.moneyif.domain.savings.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.savings.dto.SavingsRecordPreviewResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.service.SavingsRecordService;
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
}
