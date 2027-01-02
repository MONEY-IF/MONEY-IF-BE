package com.umc.moneyif.domain.finance.controller;

import com.umc.moneyif.domain.finance.dto.FixedExpenseResponse;
import com.umc.moneyif.domain.finance.dto.IncomeResponse;
import com.umc.moneyif.domain.finance.dto.MonthlyItemCreateRequest;
import com.umc.moneyif.domain.finance.dto.MonthlyItemUpdateRequest;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseCreateRequest;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseResponse;
import com.umc.moneyif.domain.finance.dto.PlannedExpenseUpdateRequest;
import com.umc.moneyif.domain.finance.service.FinanceItemService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
@Tag(name = "재정 정보", description = "소비 판정에 쓰는 재정 정보 API")
public class FinanceItemController {

    private final FinanceItemService financeItemService;

    @PostMapping("/incomes")
    @Operation(summary = "들어오는 돈 추가",
            description = "매달 들어오는 돈을 추가합니다. 대표 수입일은 온보딩에서만 정하므로 isPrimary는 항상 false입니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "추가 성공"),
            @ApiResponse(responseCode = "400", description = "필수값 누락, 1원~10억 원이나 1~31일을 벗어난 값, 50자를 넘는 이름"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<IncomeResponse>> addIncome(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @Valid @RequestBody MonthlyItemCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.created(financeItemService.addIncome(memberId, request)));
    }

    @PatchMapping("/incomes/{id}")
    @Operation(summary = "들어오는 돈 수정",
            description = "보낸 값만 바꿉니다. 빼거나 null로 보낸 값은 그대로 두고, 이름은 빈 문자열을 보내면 지워집니다. isPrimary는 바뀌지 않습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "필수값 누락, 1원~10억 원이나 1~31일을 벗어난 값, 50자를 넘는 이름"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "404", description = "없는 항목이거나 다른 회원의 항목 (FINANCE_404_1)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<IncomeResponse>> updateIncome(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @PathVariable("id") Long id,
            @Valid @RequestBody MonthlyItemUpdateRequest request) {
        return ResponseEntity.ok(
                SuccessResponse.from(financeItemService.updateIncome(memberId, id, request)));
    }

    @DeleteMapping("/incomes/{id}")
    @Operation(summary = "들어오는 돈 삭제",
            description = "본인의 들어오는 돈을 삭제합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "400", description = "항목 ID 형식 오류"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "404", description = "없는 항목이거나 다른 회원의 항목 (FINANCE_404_1)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<?>> deleteIncome(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @PathVariable("id") Long id) {
        financeItemService.deleteIncome(memberId, id);
        return ResponseEntity.ok(SuccessResponse.empty());
    }

    @PostMapping("/fixed-expenses")
    @Operation(summary = "고정지출 추가",
            description = "매달 나가는 돈을 추가합니다. 정기적금처럼 금액이 고정된 저축도 여기에 넣습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "추가 성공"),
            @ApiResponse(responseCode = "400", description = "필수값 누락, 1원~10억 원이나 1~31일을 벗어난 값, 50자를 넘는 이름"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<FixedExpenseResponse>> addFixedExpense(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @Valid @RequestBody MonthlyItemCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.created(financeItemService.addFixedExpense(memberId, request)));
    }

    @PatchMapping("/fixed-expenses/{id}")
    @Operation(summary = "고정지출 수정",
            description = "보낸 값만 바꿉니다. 빼거나 null로 보낸 값은 그대로 두고, 이름은 빈 문자열을 보내면 지워집니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "필수값 누락, 1원~10억 원이나 1~31일을 벗어난 값, 50자를 넘는 이름"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "404", description = "없는 항목이거나 다른 회원의 항목 (FINANCE_404_1)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<FixedExpenseResponse>> updateFixedExpense(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @PathVariable("id") Long id,
            @Valid @RequestBody MonthlyItemUpdateRequest request) {
        return ResponseEntity.ok(
                SuccessResponse.from(financeItemService.updateFixedExpense(memberId, id, request)));
    }

    @DeleteMapping("/fixed-expenses/{id}")
    @Operation(summary = "고정지출 삭제",
            description = "본인의 고정지출을 삭제합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "400", description = "항목 ID 형식 오류"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "404", description = "없는 항목이거나 다른 회원의 항목 (FINANCE_404_1)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<?>> deleteFixedExpense(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @PathVariable("id") Long id) {
        financeItemService.deleteFixedExpense(memberId, id);
        return ResponseEntity.ok(SuccessResponse.empty());
    }

    @PostMapping("/planned-expenses")
    @Operation(summary = "예정지출 추가",
            description = "한 번 나갈 돈을 추가합니다. 날짜는 한국 시간으로 오늘부터 입력할 수 있습니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "추가 성공"),
            @ApiResponse(responseCode = "400", description = "필수값 누락, 1원~10억 원을 벗어난 금액, 50자를 넘는 이름, 지난 날짜 (FINANCE_400_2)"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<PlannedExpenseResponse>> addPlannedExpense(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @Valid @RequestBody PlannedExpenseCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(SuccessResponse.created(financeItemService.addPlannedExpense(memberId, request)));
    }

    @PatchMapping("/planned-expenses/{id}")
    @Operation(summary = "예정지출 수정",
            description = "보낸 값만 바꿉니다. 빼거나 null로 보낸 값은 그대로 두고, 이름은 빈 문자열을 보내면 지워집니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "필수값 누락, 1원~10억 원을 벗어난 금액, 50자를 넘는 이름, 지난 날짜 (FINANCE_400_2)"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "404", description = "없는 항목이거나 다른 회원의 항목 (FINANCE_404_1)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<PlannedExpenseResponse>> updatePlannedExpense(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @PathVariable("id") Long id,
            @Valid @RequestBody PlannedExpenseUpdateRequest request) {
        return ResponseEntity.ok(
                SuccessResponse.from(financeItemService.updatePlannedExpense(memberId, id, request)));
    }

    @DeleteMapping("/planned-expenses/{id}")
    @Operation(summary = "예정지출 삭제",
            description = "본인의 예정지출을 삭제합니다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "삭제 성공"),
            @ApiResponse(responseCode = "400", description = "항목 ID 형식 오류"),
            @ApiResponse(responseCode = "401", description = "토큰 누락·만료·유효하지 않음 또는 회원 정보 없음"),
            @ApiResponse(responseCode = "404", description = "없는 항목이거나 다른 회원의 항목 (FINANCE_404_1)"),
            @ApiResponse(responseCode = "500", description = "서버 내부 오류")
    })
    public ResponseEntity<SuccessResponse<?>> deletePlannedExpense(
            @Parameter(hidden = true)
            @RequestAttribute(name = "memberId", required = false) Long memberId,
            @PathVariable("id") Long id) {
        financeItemService.deletePlannedExpense(memberId, id);
        return ResponseEntity.ok(SuccessResponse.empty());
    }
}
