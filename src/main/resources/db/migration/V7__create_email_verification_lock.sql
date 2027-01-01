-- 인증번호 발송 동시 요청 제어용 "자리"
--
-- 같은 이메일로 동시에 발송 요청이 들어오면, 재발송 1분 제한과 24시간 5회 제한이
-- 모두 "읽고 나서 쓰는" 구조라 그대로 뚫린다. 두 요청이 같은 시점을 읽고
-- 둘 다 통과해버리기 때문이다.
--
-- email_verification 행 자체를 잠글 수는 없다. 첫 요청에는 잠글 행이 아직 없고,
-- member 행도 가입 전이라 없다. 그래서 이메일마다 잠글 자리를 하나 만들어 둔다.
-- 발송 요청은 이 자리를 FOR UPDATE NOWAIT으로 먼저 잡고, 못 잡으면 429를 받는다.
--
-- 행은 이메일당 하나만 쌓이고 지우지 않는다. 24시간 5회 제한은 email_verification의
-- 행 개수로 세므로, 발급 이력 구조는 그대로 둔다.
CREATE TABLE email_verification_lock
(
    email_verification_lock_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '발송 잠금 ID',
    email                      VARCHAR(255) NOT NULL COMMENT '이메일',
    purpose                    VARCHAR(20)  NOT NULL COMMENT '용도: SIGNUP, PASSWORD_RESET',
    created_at                 DATETIME(6)  NOT NULL COMMENT '생성 시각',
    updated_at                 DATETIME(6)  NOT NULL COMMENT '수정 시각',
    PRIMARY KEY (email_verification_lock_id),
    CONSTRAINT uk_email_verification_lock_email_purpose UNIQUE (email, purpose)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci COMMENT = '인증번호 발송 잠금';
