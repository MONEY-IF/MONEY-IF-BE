package com.umc.moneyif.domain.savings.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.umc.moneyif.domain.moa.entity.GrowthStage;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** 기간 정보는 마지막 정산 기준이며, 지급량은 이번 요청 전체의 합계다. */
@JsonInclude(JsonInclude.Include.ALWAYS)
public record SavingsSettlementResponse(
        @Schema(description = "이번 요청에서 실제 정산한 기간 수. 쉬는 기간 제외", example = "3")
        int settledCount,
        @Schema(description = "최근 정산 ID. 0건이면 null", nullable = true)
        Long settlementId,
        @Schema(description = "최근 정산 기간 ID. 0건이면 null", nullable = true)
        Long periodId,
        @Schema(description = "최근 정산 기간 시작일. 0건이면 null", nullable = true)
        LocalDate periodStartDate,
        @Schema(description = "최근 정산 기간 마감일. 0건이면 null", nullable = true)
        LocalDate periodEndDate,
        @Schema(description = "최근 정산 기간 목표 금액. 0건이면 null", nullable = true)
        Long targetAmount,
        @Schema(description = "최근 정산 기간 저축 합계. 0건이면 null", nullable = true)
        Long savedAmount,
        @Schema(description = "최근 정산 지킴률. 소수점 버림, 최대 100. 0건이면 null", nullable = true)
        BigDecimal achievementRate,
        @Schema(description = "이번 요청의 지급 경험치 합계. 0건이면 0")
        BigDecimal experienceAmount,
        @Schema(description = "전체 정산 후 누적 경험치")
        BigDecimal totalExperience,
        @Schema(description = "전체 정산 시작 전 상태")
        MoaStatus statusBefore,
        @Schema(description = "전체 정산 완료 후 상태. 0건이면 Before와 동일")
        MoaStatus statusAfter,
        @Schema(description = "전체 정산 시작 전 성장 단계")
        GrowthStage growthStageBefore,
        @Schema(description = "전체 정산 완료 후 성장 단계")
        GrowthStage growthStageAfter,
        @Schema(description = "전체 정산으로 성장 단계가 상승했는지. 0건이면 false")
        boolean hasGrown,
        @Schema(description = "회원의 첫 정산 포함 여부. 악화 방지는 첫 한 기간에만 적용. 0건이면 false")
        @JsonProperty("isFirstSettlement") boolean isFirstSettlement,
        @Schema(description = "목표 달성 보상 합계. 0건이면 0")
        int achievementRewardAcorn,
        @Schema(description = "초과 저축 보상 합계. 0건이면 0")
        int excessRewardAcorn,
        @Schema(description = "전체 보상 반영 후 도토리 잔액")
        Long acornBalance,
        @Schema(description = "최근 정산 시각. 0건이면 null", nullable = true,
                type = "string", example = "2027-01-26 09:00:00")
        @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime settledAt,
        @Schema(description = "다음 성장 단계까지 필요한 경험치. 어른이면 0")
        BigDecimal experienceToNextStage
) {
}
