package com.umc.moneyif.domain.finance.controller;

import com.umc.moneyif.domain.finance.dto.FinanceProfileResponse;
import com.umc.moneyif.domain.finance.dto.FinanceProfileUpdateRequest;
import com.umc.moneyif.domain.finance.dto.FinanceResponse;
import com.umc.moneyif.domain.finance.service.FinanceService;
import com.umc.moneyif.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
@Tag(name = "재정 정보", description = "소비 판정에 쓰는 재정 정보 API")
public class FinanceController {

    private final FinanceService financeService;

    @GetMapping
    @Operation(summary = "재정 정보 조회",
            description = "잔액, 생활비, 마지노선, 수입, 고정지출, 예정지출, 저축 계획을 한 번에 조회합니다. "
                    + "아직 입력하지 않은 회원도 200과 빈 값을 받습니다. "
                    + "savingPlan의 savingDate가 오늘이고 remainingAmount가 0보다 크면 오늘 저축이 아직 안 빠진 상태입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<FinanceResponse>> get(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId) {
        return ResponseEntity.ok(SuccessResponse.from(financeService.get(memberId)));
    }

    @PatchMapping("/profile")
    @Operation(summary = "잔액·하루 생활비·마지노선 저장",
            description = "보낸 값만 바꾸고, 저장한 뒤의 값 전체를 돌려줍니다. "
                    + "잔액을 보내면 금액이 같아도 입력일이 오늘로 바뀌므로, 잔액 확인의 [맞아]에도 사용합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "저장 성공"),
            @ApiResponse(responseCode = "400", description = "0원 미만의 생활비·마지노선, 10억 원 초과, 숫자가 아닌 값"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<FinanceProfileResponse>> updateProfile(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @Valid @RequestBody FinanceProfileUpdateRequest request) {
        return ResponseEntity.ok(
                SuccessResponse.from(financeService.updateProfile(memberId, request)));
    }
}
