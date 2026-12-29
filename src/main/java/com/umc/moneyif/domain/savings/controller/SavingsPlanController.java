package com.umc.moneyif.domain.savings.controller;

import com.umc.moneyif.domain.savings.dto.SavingsPlanCreateRequest;
import com.umc.moneyif.domain.savings.dto.SavingsPlanCreateResponse;
import com.umc.moneyif.domain.savings.service.SavingsPlanService;
import com.umc.moneyif.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/savings")
@RequiredArgsConstructor
@Tag(name = "저축", description = "저축 설정 및 기록 API")
public class SavingsPlanController {

    private final SavingsPlanService savingsPlanService;

    @PostMapping("/plan")
    @Operation(summary = "저축 설정 등록",
            description = "저축 설정과 첫 저축 기간을 생성합니다. 첫 기간도 목표 전액을 적용하며, 이미 설정이 있으면 409를 반환합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "저축 설정 및 첫 기간 생성 성공"),
            @ApiResponse(responseCode = "400", description = "입력값 오류"),
            @ApiResponse(responseCode = "401", description = "인증된 회원 정보 없음"),
            @ApiResponse(responseCode = "409", description = "저축 설정 중복 (SAVINGS_409_1)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<SavingsPlanCreateResponse>> create(
            // TODO: JWT 인증 연동 시 로그인 회원 ID 전달 방식에 맞춰 변경한다.
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @Valid @RequestBody SavingsPlanCreateRequest request) {
        SavingsPlanCreateResponse response = savingsPlanService.create(memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.created(response));
    }
}
