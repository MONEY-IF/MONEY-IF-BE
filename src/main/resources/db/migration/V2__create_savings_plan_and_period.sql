-- 저축 설정
CREATE TABLE savings_plan
(
    savings_plan_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '저축 설정 ID',
    member_id       BIGINT       NOT NULL COMMENT '회원 ID',
    monthly_amount  BIGINT       NOT NULL COMMENT '매 기간 기본 저축 목표 금액',
    saving_day      TINYINT      NULL COMMENT '매월 저축일. 말일 기준이면 NULL',
    is_month_end    BOOLEAN      NOT NULL COMMENT '말일 저축 여부',
    purpose_name    VARCHAR(100) NULL COMMENT '모으는 목적',
    purpose_amount  BIGINT       NULL COMMENT '모으는 목표 금액',
    next_is_rest    BOOLEAN      NOT NULL DEFAULT FALSE COMMENT '다음 기간 쉬기 예약 여부',
    created_at      DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at      DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (savings_plan_id),
    CONSTRAINT uk_savings_plan_member UNIQUE (member_id),
    CONSTRAINT fk_savings_plan_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '저축 설정';

-- 기간별 저축 계획
CREATE TABLE savings_period
(
    savings_period_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '기간별 저축 계획 ID',
    member_id         BIGINT      NOT NULL COMMENT '회원 ID',
    base_amount       BIGINT      NOT NULL COMMENT '기본 목표 금액',
    target_amount     BIGINT      NOT NULL COMMENT '해당 기간 적용 목표 금액',
    is_rest           BOOLEAN     NOT NULL COMMENT '쉬는 기간 여부',
    period_start_date DATE        NOT NULL COMMENT '기간 시작일',
    period_end_date   DATE        NOT NULL COMMENT '기간 마감일',
    created_at        DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at        DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (savings_period_id),
    CONSTRAINT uk_savings_period_member_start UNIQUE (member_id, period_start_date),
    CONSTRAINT fk_savings_period_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '기간별 저축 계획';
