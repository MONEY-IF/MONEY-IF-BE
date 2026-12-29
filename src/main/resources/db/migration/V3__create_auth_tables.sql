-- 약관 동의
CREATE TABLE member_agreement
(
    member_agreement_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '약관 동의 ID',
    member_id           BIGINT      NOT NULL COMMENT '회원 ID',
    terms_type          VARCHAR(30) NOT NULL COMMENT '약관 종류: AGE_14, SERVICE, PRIVACY, NOTIFICATION',
    is_agreed           BOOLEAN     NOT NULL COMMENT '동의 여부',
    agreed_at           DATETIME(6) NULL COMMENT '동의 시각. 동의하지 않았으면 NULL',
    created_at          DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at          DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (member_agreement_id),
    CONSTRAINT uk_member_agreement_member_terms UNIQUE (member_id, terms_type),
    CONSTRAINT fk_member_agreement_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '약관 동의';

-- 이메일 인증
-- 가입 전에도 발급하므로 회원 FK를 두지 않음
CREATE TABLE email_verification
(
    email_verification_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '이메일 인증 ID',
    email                 VARCHAR(255) NOT NULL COMMENT '이메일',
    code                  VARCHAR(6)   NOT NULL COMMENT '인증번호 6자리',
    purpose               VARCHAR(20)  NOT NULL COMMENT '용도: SIGNUP, PASSWORD_RESET',
    attempt_count         INT          NOT NULL DEFAULT 0 COMMENT '인증번호 틀린 횟수. 5번이면 무효',
    expires_at            DATETIME(6)  NOT NULL COMMENT '만료 시각. 발급 후 5분',
    verified_at           DATETIME(6)  NULL COMMENT '인증 완료 시각. 미인증이면 NULL',
    created_at            DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at            DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (email_verification_id),
    INDEX idx_email_verification_email_purpose (email, purpose)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '이메일 인증';

-- 로그인 유지
-- 리프레시 토큰 원본은 저장하지 않고 SHA-256 hex 64자만 저장함
CREATE TABLE refresh_token
(
    refresh_token_id BIGINT      NOT NULL AUTO_INCREMENT COMMENT '토큰 ID',
    member_id        BIGINT      NOT NULL COMMENT '회원 ID',
    token_hash       VARCHAR(64) NOT NULL COMMENT '리프레시 토큰 SHA-256 해시',
    expires_at       DATETIME(6) NOT NULL COMMENT '만료 시각. 발급 후 60일',
    created_at       DATETIME(6) NOT NULL COMMENT '생성 시각',
    updated_at       DATETIME(6) NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (refresh_token_id),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_member FOREIGN KEY (member_id) REFERENCES member (member_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '로그인 유지';
