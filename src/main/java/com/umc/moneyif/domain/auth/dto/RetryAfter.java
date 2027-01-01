package com.umc.moneyif.domain.auth.dto;

/** 429 응답의 data에 실어 보내는 값. 프론트의 재발송 버튼 쿨다운에 쓴다. */
public record RetryAfter(long retryAfterSeconds) {
}
