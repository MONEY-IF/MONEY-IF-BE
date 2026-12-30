package com.umc.moneyif.global.mail;

import lombok.extern.slf4j.Slf4j;

/**
 * 메일을 보내지 않고 내용을 로그로 출력한다. 팀원이 각자 키 없이 개발하기 위한 것이다.
 *
 * <p>본문에 인증번호가 그대로 찍히므로 배포 환경에서는 절대 쓰지 않는다.
 * {@link MailConfig}가 prod 프로필에서 이 구현체를 만들지 않도록 막는다.
 */
@Slf4j
public class LoggingMailSender implements MailSender {

    @Override
    public void send(String to, String subject, String body) {
        log.info("""
                
                ┌─ 메일 발송 (실제로 보내지 않음) ─────────────────────
                │ 받는 사람 : {}
                │ 제목      : {}
                │ 본문      : {}
                └──────────────────────────────────────────────────
                RESEND_API_KEY를 설정하면 실제로 발송됩니다.""", to, subject, body);
    }
}
