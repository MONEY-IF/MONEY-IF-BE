package com.umc.moneyif.domain.savings.controller;

import com.umc.moneyif.domain.savings.dto.SavingsSettlementPendingResponse;
import com.umc.moneyif.domain.savings.dto.SavingsSettlementResponse;
import com.umc.moneyif.domain.savings.service.SavingsSettlementExecutionService;
import com.umc.moneyif.domain.savings.service.SavingsSettlementService;
import com.umc.moneyif.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/savings/settlements")
@RequiredArgsConstructor
@Tag(name = "저축", description = "저축 설정 및 기록 API")
public class SavingsSettlementController {

    private final SavingsSettlementService savingsSettlementService;
    private final SavingsSettlementExecutionService savingsSettlementExecutionService;

    @PostMapping
    @Operation(summary = "기간별 저축 일괄 정산 실행",
            description = "요청 본문 없이 인증 회원의 마감된 미정산 기간을 오래된 순서로 모두 정산합니다. "
                    + "누락된 기간과 현재 기간을 생성하며, 쉬는 기간은 정산 횟수에서 제외합니다. "
                    + "기간 정보는 최근 정산 기준, 지급 경험치와 보상은 전체 합계입니다. "
                    + "상태와 성장 단계는 전체 처리 전후를 반환합니다. "
                    + "정산 대상이 없으면 200과 settledCount=0, 최근 정산 필드는 null을 반환합니다. "
                    + "전체 처리는 하나의 트랜잭션으로 실행되며 실패 시 롤백됩니다.",
            parameters = @Parameter(name = "Authorization", in = ParameterIn.HEADER,
                    required = true, description = "Bearer {accessToken}",
                    schema = @Schema(type = "string")))
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "일괄 정산 및 경험치·상태·보상 반영 성공"),
            @ApiResponse(responseCode = "200", description = "정산 대상 없음. 처리 0건"),
            @ApiResponse(responseCode = "400", description = "정산 계산·누적 값의 허용 범위 오류"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·무효 또는 회원 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류. 전체 처리 롤백")
    })
    public ResponseEntity<SuccessResponse<SavingsSettlementResponse>> settleAll(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId) {
        SavingsSettlementResponse response = savingsSettlementExecutionService.settleAll(memberId);
        if (response.settledCount() == 0) {
            return ResponseEntity.ok(SuccessResponse.from(response));
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.created(response));
    }

    @PostMapping("/pending")
    @Operation(summary = "저축 정산 준비",
            description = "앱의 저축 진입 흐름에서 기록 보충·등록 전에 호출합니다. 요청 본문은 없습니다. "
                    + "회원 잠금 아래 누락된 저축 기간을 현재까지 준비하고 직전 기간의 합계를 반환합니다. "
                    + "쉬는 기간과 목표 금액이 없는 기간은 대상에서 제외합니다. "
                    + "직전 기간이 대상이 아니거나 생성되지 않았으면 period는 null이며, "
                    + "더 오래된 기간으로 대체하지 않습니다. 팝업은 period가 있을 때 표시합니다. "
                    + "period가 null이어도 오래된 미정산 기간이 있을 수 있으므로 일괄 정산 POST를 호출합니다. "
                    + "쉬는 기간 종료 후에도 호출해야 현재 기간을 준비할 수 있습니다. "
                    + "반복 호출해도 기간을 중복 생성하지 않습니다. 정산·경험치·보상은 반영하지 않습니다.",
            parameters = @Parameter(name = "Authorization", in = ParameterIn.HEADER,
                    required = true, description = "Bearer {accessToken}",
                    schema = @Schema(type = "string")))
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "기간 준비 및 직전 기간 확인 완료. 대상이 없으면 period=null"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<SavingsSettlementPendingResponse>> pending(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId) {
        return ResponseEntity.ok(SuccessResponse.from(savingsSettlementService.pending(memberId)));
    }
}
