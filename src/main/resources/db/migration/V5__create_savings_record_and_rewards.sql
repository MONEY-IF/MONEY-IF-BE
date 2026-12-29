-- 저축 기록
CREATE TABLE savings_record
(
    savings_record_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '저축 기록 ID',
    savings_period_id BIGINT      NOT NULL COMMENT '기간별 저축 계획 ID',
    amount            BIGINT      NOT NULL COMMENT '저축 금액',
    saved_on          DATE        NOT NULL COMMENT '실제 저축한 날짜',
    source_type       VARCHAR(20) NOT NULL COMMENT '기록 출처',
    created_at        DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at        DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (savings_record_id),
    INDEX idx_savings_record_period (savings_period_id),
    CONSTRAINT fk_savings_record_period FOREIGN KEY (savings_period_id)
        REFERENCES savings_period (savings_period_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '저축 기록';

-- 모아
CREATE TABLE moa
(
    moa_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '모아 ID',
    member_id BIGINT NOT NULL COMMENT '회원 ID',
    total_experience DECIMAL(15,2) NOT NULL COMMENT '누적 경험치',
    status VARCHAR(20) NOT NULL COMMENT '실제 상태',
    acorn_balance BIGINT NOT NULL COMMENT '보유 도토리',
    last_home_visited_at DATETIME(6) NULL COMMENT '마지막 홈 방문 시각',
    created_at DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (moa_id),
    CONSTRAINT uk_moa_member UNIQUE (member_id),
    CONSTRAINT fk_moa_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '모아';

-- 시작 가이드 진행
CREATE TABLE guide_progress
(
    guide_progress_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '시작 가이드 진행 ID',
    member_id BIGINT NOT NULL COMMENT '회원 ID',
    first_saving_completed_at DATETIME(6) NULL COMMENT '첫 저축 기록 완료 시각',
    first_consultation_completed_at DATETIME(6) NULL COMMENT '첫 소비 상담 완료 시각',
    created_at DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (guide_progress_id),
    CONSTRAINT uk_guide_progress_member UNIQUE (member_id),
    CONSTRAINT fk_guide_progress_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '시작 가이드 진행';

-- 기간 정산
CREATE TABLE savings_settlement
(
    savings_settlement_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '기간 정산 ID',
    savings_period_id BIGINT NOT NULL COMMENT '기간별 저축 계획 ID',
    target_amount BIGINT NOT NULL COMMENT '정산 당시 목표 금액',
    saved_amount BIGINT NOT NULL COMMENT '정산 당시 저축 합계',
    achievement_rate DECIMAL(7,2) NOT NULL COMMENT '지킴률',
    experience_amount DECIMAL(7,2) NOT NULL COMMENT '지급 경험치',
    status_before VARCHAR(20) NOT NULL COMMENT '정산 전 상태',
    status_after VARCHAR(20) NOT NULL COMMENT '정산 후 상태',
    settled_at DATETIME(6) NOT NULL COMMENT '정산 시각',
    PRIMARY KEY (savings_settlement_id),
    CONSTRAINT uk_savings_settlement_savings_period UNIQUE (savings_period_id),
    CONSTRAINT fk_savings_settlement_savings_period FOREIGN KEY (savings_period_id) REFERENCES savings_period (savings_period_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '기간 정산';

-- 보상 지급 내역
CREATE TABLE reward_grant
(
    reward_grant_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '보상 지급 내역 ID',
    member_id BIGINT NOT NULL COMMENT '회원 ID',
    reward_type VARCHAR(30) NOT NULL COMMENT '보상 종류',
    savings_settlement_id BIGINT NULL COMMENT '기간 정산 ID',
    acorn_amount BIGINT NOT NULL COMMENT '지급 도토리',
    granted_at DATETIME(6) NOT NULL COMMENT '지급 시각',
    savings_period_id BIGINT NULL COMMENT '구간 보상 대상 기간 ID',
    milestone_percent TINYINT NULL COMMENT '지급 완료 구간: 25, 50, 75, 100',
    PRIMARY KEY (reward_grant_id),
    CONSTRAINT uk_reward_grant_period_milestone UNIQUE (savings_period_id, milestone_percent),
    CONSTRAINT fk_reward_grant_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT fk_reward_grant_savings_settlement FOREIGN KEY (savings_settlement_id) REFERENCES savings_settlement (savings_settlement_id),
    CONSTRAINT fk_reward_grant_savings_period FOREIGN KEY (savings_period_id) REFERENCES savings_period (savings_period_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '보상 지급 내역';

-- 도토리 변동 내역
CREATE TABLE acorn_transaction
(
    acorn_transaction_id BIGINT NOT NULL AUTO_INCREMENT COMMENT '도토리 변동 내역 ID',
    member_id BIGINT NOT NULL COMMENT '회원 ID',
    transaction_type VARCHAR(30) NOT NULL COMMENT '변동 종류',
    reward_grant_id BIGINT NULL COMMENT '보상 지급 ID',
    amount BIGINT NOT NULL COMMENT '도토리 증감량',
    balance_after BIGINT NOT NULL COMMENT '변동 후 보유 도토리',
    created_at DATETIME(6) NOT NULL COMMENT '생성 시각',
    PRIMARY KEY (acorn_transaction_id),
    CONSTRAINT fk_acorn_transaction_member FOREIGN KEY (member_id) REFERENCES member (member_id),
    CONSTRAINT fk_acorn_transaction_reward_grant FOREIGN KEY (reward_grant_id) REFERENCES reward_grant (reward_grant_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '도토리 변동 내역';
