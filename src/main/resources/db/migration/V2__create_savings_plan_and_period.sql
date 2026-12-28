CREATE TABLE savings_plan
(
    savings_plan_id BIGINT       NOT NULL AUTO_INCREMENT,
    member_id       BIGINT       NOT NULL,
    monthly_amount  BIGINT       NOT NULL,
    saving_day      TINYINT      NULL,
    is_month_end    BOOLEAN      NOT NULL,
    purpose_name    VARCHAR(100) NULL,
    purpose_amount  BIGINT       NULL,
    next_is_rest    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at      DATETIME(6)  NOT NULL,
    updated_at      DATETIME(6)  NOT NULL,
    PRIMARY KEY (savings_plan_id),
    CONSTRAINT uk_savings_plan_member UNIQUE (member_id),
    CONSTRAINT fk_savings_plan_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;

CREATE TABLE savings_period
(
    savings_period_id BIGINT      NOT NULL AUTO_INCREMENT,
    member_id         BIGINT      NOT NULL,
    base_amount       BIGINT      NOT NULL,
    target_amount     BIGINT      NOT NULL,
    is_rest           BOOLEAN     NOT NULL,
    period_start_date DATE        NOT NULL,
    period_end_date   DATE        NOT NULL,
    created_at        DATETIME(6) NOT NULL,
    updated_at        DATETIME(6) NOT NULL,
    PRIMARY KEY (savings_period_id),
    CONSTRAINT uk_savings_period_member_start UNIQUE (member_id, period_start_date),
    CONSTRAINT fk_savings_period_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci;
