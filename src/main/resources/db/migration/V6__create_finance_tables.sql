-- 재정 프로필
CREATE TABLE finance_profile
(
    finance_profile_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '재정 프로필 ID',
    member_id          BIGINT      NOT NULL COMMENT '회원 ID',
    balance            BIGINT      NULL COMMENT '통장 잔액. 음수 가능, 입력 전에는 NULL',
    balance_entered_on DATE        NULL COMMENT '잔액을 입력하거나 맞다고 확인한 날. 잔액이 없으면 NULL',
    daily_living_cost  BIGINT      NULL COMMENT '하루 생활비. 입력 전에는 NULL',
    floor_amount       BIGINT      NOT NULL DEFAULT 0 COMMENT '마지노선. 비우면 0원',
    created_at         DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at         DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (finance_profile_id),
    CONSTRAINT uk_finance_profile_member UNIQUE (member_id),
    CONSTRAINT fk_finance_profile_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT ck_finance_profile_balance_date CHECK ((balance IS NULL) = (balance_entered_on IS NULL)),
    CONSTRAINT ck_finance_profile_living_cost CHECK (daily_living_cost >= 0),
    CONSTRAINT ck_finance_profile_floor CHECK (floor_amount >= 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '재정 프로필';

-- 들어오는 돈
CREATE TABLE income
(
    income_id    BIGINT      NOT NULL AUTO_INCREMENT COMMENT '들어오는 돈 ID',
    member_id    BIGINT      NOT NULL COMMENT '회원 ID',
    name         VARCHAR(50) NULL COMMENT '이름',
    amount       BIGINT      NULL COMMENT '금액. 온보딩에서 날짜만 받으면 NULL이고 계산에서 제외',
    day_of_month TINYINT     NOT NULL COMMENT '매월 들어오는 날. 그날이 없는 달은 말일',
    is_primary   BOOLEAN     NOT NULL DEFAULT FALSE COMMENT '온보딩에서 고른 대표 수입일 여부',
    created_at   DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at   DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (income_id),
    INDEX idx_income_member (member_id),
    CONSTRAINT fk_income_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT ck_income_amount CHECK (amount > 0),
    CONSTRAINT ck_income_day CHECK (day_of_month BETWEEN 1 AND 31)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '들어오는 돈';

-- 고정지출
CREATE TABLE fixed_expense
(
    fixed_expense_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '고정지출 ID',
    member_id        BIGINT      NOT NULL COMMENT '회원 ID',
    name             VARCHAR(50) NULL COMMENT '이름',
    amount           BIGINT      NOT NULL COMMENT '금액',
    day_of_month     TINYINT     NOT NULL COMMENT '매월 빠지는 날. 그날이 없는 달은 말일',
    created_at       DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at       DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (fixed_expense_id),
    INDEX idx_fixed_expense_member (member_id),
    CONSTRAINT fk_fixed_expense_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT ck_fixed_expense_amount CHECK (amount > 0),
    CONSTRAINT ck_fixed_expense_day CHECK (day_of_month BETWEEN 1 AND 31)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '고정지출';

-- 예정지출
CREATE TABLE planned_expense
(
    planned_expense_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '예정지출 ID',
    member_id          BIGINT      NOT NULL COMMENT '회원 ID',
    name               VARCHAR(50) NULL COMMENT '이름',
    amount             BIGINT      NOT NULL COMMENT '금액',
    planned_date       DATE        NOT NULL COMMENT '한 번 나가는 날. 지난 날짜 입력은 서버에서 막음',
    created_at         DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at         DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (planned_expense_id),
    INDEX idx_planned_expense_member_date (member_id, planned_date),
    CONSTRAINT fk_planned_expense_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT ck_planned_expense_amount CHECK (amount > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '예정지출';
