package com.umc.moneyif.domain.savings.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.moneyif.domain.moa.entity.GrowthStage;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 기간 정보는 마지막 정산 기준이며, 지급량은 이번 요청 전체의 합계다. */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record SavingsSettlementResponse(
        int settledCount,
        Long settlementId,
        Long periodId,
        LocalDate periodStartDate,
        LocalDate periodEndDate,
        Long targetAmount,
        Long savedAmount,
        BigDecimal achievementRate,
        BigDecimal experienceAmount,
        BigDecimal totalExperience,
        MoaStatus statusBefore,
        MoaStatus statusAfter,
        GrowthStage growthStageBefore,
        GrowthStage growthStageAfter,
        boolean hasGrown,
        @JsonProperty("isFirstSettlement") boolean isFirstSettlement,
        int achievementRewardAcorn,
        int excessRewardAcorn,
        Long acornBalance,
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime settledAt,
        BigDecimal experienceToNextStage
) {
}
