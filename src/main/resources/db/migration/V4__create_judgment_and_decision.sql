-- 소비 판정
CREATE TABLE judgment
(
    judgment_id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '판정 ID',
    member_id           BIGINT       NOT NULL COMMENT '회원 ID',
    consultation_key    VARCHAR(36)  NOT NULL COMMENT '상담 키. 같은 상담의 재요청을 횟수에서 제외하는 데 사용',
    input_text          VARCHAR(500) NULL COMMENT '사용자가 입력한 고민 문장',
    item_name           VARCHAR(100) NOT NULL COMMENT '항목',
    amount              BIGINT       NOT NULL COMMENT '소비 금액',
    purchase_date       DATE         NOT NULL COMMENT '구매 예정일',
    status              VARCHAR(20)  NOT NULL COMMENT '판정 상태: SAFE, SAVING_BREACH, FLOOR_BREACH, INSUFFICIENT',
    limit_c1            BIGINT       NOT NULL COMMENT '저축을 지키며 쓸 수 있는 한도. 음수 가능',
    limit_c2            BIGINT       NOT NULL COMMENT '저축을 멈추면 쓸 수 있는 한도. 음수 가능',
    limit_c3            BIGINT       NOT NULL COMMENT '통장을 다 쓰면 쓸 수 있는 한도. 음수 가능',
    required_adjustment BIGINT       NOT NULL COMMENT '필요 조정액',
    result_json         JSON         NOT NULL COMMENT '날짜별 잔액, 대안 등 상세 결과',
    ai_explanation      TEXT         NULL COMMENT 'AI 설명. 생성 전에는 NULL',
    is_counted          BOOLEAN      NOT NULL DEFAULT TRUE COMMENT '하루 3회 제한에 포함되는지',
    created_at          DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at          DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (judgment_id),
    INDEX idx_judgment_member_created (member_id, created_at),
    INDEX idx_judgment_member_consultation (member_id, consultation_key),
    CONSTRAINT fk_judgment_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '소비 판정';

-- 결정
-- 판정 하나에 결정 하나. 결정하지 않고 끝낼 수도 있음
CREATE TABLE decision
(
    decision_id      BIGINT      NOT NULL AUTO_INCREMENT COMMENT '결정 ID',
    judgment_id      BIGINT      NOT NULL COMMENT '판정 ID',
    decision_type    VARCHAR(20) NOT NULL COMMENT '결정 종류: BUY, POSTPONE, SKIP',
    actual_amount    BIGINT      NULL COMMENT '실제 쓴 금액. BUY일 때만 사용',
    postponed_to     DATE        NULL COMMENT '미룬 날짜. POSTPONE일 때만 사용',
    protected_amount BIGINT      NOT NULL COMMENT '지킨 저축 금액',
    created_at       DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at       DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (decision_id),
    CONSTRAINT uk_decision_judgment UNIQUE (judgment_id),
    CONSTRAINT fk_decision_judgment FOREIGN KEY (judgment_id) REFERENCES judgment (judgment_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '결정';
