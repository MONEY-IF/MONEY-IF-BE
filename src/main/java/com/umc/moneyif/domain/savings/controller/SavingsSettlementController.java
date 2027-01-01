package com.umc.moneyif.domain.savings.controller;

import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.service.SavingsSettlementService;
import com.umc.moneyif.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/savings/settlements")
@RequiredArgsConstructor
@Tag(name = "저축", description = "저축 설정 및 기록 API")
public class SavingsSettlementController {

    private final SavingsSettlementService savingsSettlementService;

    @GetMapping("/pending")
    @Operation(summary = "정산 대상 및 저축 합계 조회",
            description = "전체 미정산 대상 존재 여부와 직전 기간의 저축 합계를 조회합니다. "
                    + "쉬는 기간과 목표 금액이 없는 기간은 대상에서 제외합니다. "
                    + "직전 기간이 대상이 아니거나 생성되지 않았으면 period는 null이며, "
                    + "더 오래된 기간으로 대체하지 않습니다. 팝업은 period가 있을 때 표시합니다. "
                    + "조회로 데이터를 변경하지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공. 대상이 없어도 정상 응답"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<SavingsSettlementPendingResponse>> pending(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId) {
        return ResponseEntity.ok(SuccessResponse.from(savingsSettlementService.pending(memberId)));
    }
}
