package com.umc.moneyif.domain.savings.controller;

import com.umc.moneyif.domain.savings.dto.SavingsRecordCreateResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordPreviewResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.service.SavingsRecordService;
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
@RequestMapping("/api/savings/records")
@RequiredArgsConstructor
@Tag(name = "저축", description = "저축 설정 및 기록 API")
public class SavingsRecordController {

    private final SavingsRecordService savingsRecordService;

    @PostMapping("/preview")
    @Operation(summary = "저축 기록 미리보기",
            description = "기록을 저장하지 않고 기간 저축 합계, 지킴률과 예상 구간 보상을 계산합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "저축 기록 미리보기 성공"),
            @ApiResponse(responseCode = "400", description = "입력값 오류 또는 기록 불가능한 기간"),
            @ApiResponse(responseCode = "401", description = "인증된 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<SavingsRecordPreviewResponse>> preview(
            // TODO: JWT 인증 연동 시 로그인 회원 ID 전달 방식에 맞춰 변경한다.
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @Valid @RequestBody SavingsRecordRequest request) {
        SavingsRecordPreviewResponse response = savingsRecordService.preview(memberId, request);
        return ResponseEntity.ok(SuccessResponse.from(response));
    }

    @PostMapping
    @Operation(summary = "저축 기록 등록",
            description = "실제 저축일이 속한 기간에 기록을 저장하고 구간 보상과 시작 가이드 보상을 반영합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "저축 기록 저장 및 보상 반영 성공"),
            @ApiResponse(responseCode = "400", description = "입력값 오류 또는 기록 불가능한 기간"),
            @ApiResponse(responseCode = "401", description = "인증된 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<SavingsRecordCreateResponse>> create(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @Valid @RequestBody SavingsRecordRequest request) {
        SavingsRecordCreateResponse response = savingsRecordService.create(memberId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(SuccessResponse.created(response));
    }
}
