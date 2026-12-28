-- 회원
CREATE TABLE member
(
    member_id    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '회원 ID',
    email        VARCHAR(255) NULL COMMENT '이메일. 카카오 회원도 저장, 탈퇴 시 비움',
    password     VARCHAR(255) NULL COMMENT '비밀번호 BCrypt 해시. 이메일 회원만 사용',
    nickname     VARCHAR(10)  NULL COMMENT '닉네임',
    provider     VARCHAR(20)  NOT NULL COMMENT '가입 방법: LOCAL, KAKAO',
    provider_id  VARCHAR(100) NULL COMMENT '카카오 회원번호. 카카오 회원만 사용, 탈퇴 시 비움',
    withdrawn_at DATETIME(6)  NULL COMMENT '탈퇴 시각. 30일 뒤 완전 삭제',
    created_at   DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at   DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (member_id),
    CONSTRAINT uk_member_email UNIQUE (email),
    CONSTRAINT uk_member_provider UNIQUE (provider, provider_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '회원';
