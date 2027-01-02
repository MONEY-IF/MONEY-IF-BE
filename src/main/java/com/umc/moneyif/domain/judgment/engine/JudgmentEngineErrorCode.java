package com.umc.moneyif.domain.judgment.engine;

import com.umc.moneyif.global.response.code.BaseResponseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum JudgmentEngineErrorCode implements BaseResponseCode {

    PURCHASE_DATE_TOO_FAR("ENGINE_400_1", 400, "구매일은 오늘부터 12개월 안에서 골라주세요."),
    PURCHASE_DATE_PAST("ENGINE_400_2", 400, "지난 날짜는 고를 수 없습니다.");

    private final String code;
    private final int httpStatus;
    private final String message;
}
