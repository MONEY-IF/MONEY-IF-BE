package com.umc.moneyif.global.mail;

/**
 * 메일 발송 창구. 보내는 수단(Resend, 로그 출력 등)은 구현체가 정한다.
 */
public interface MailSender {

    /**
     * @param to      받는 사람 주소
     * @param subject 제목
     * @param body    본문. 지금은 평문만 쓴다.
     */
    void send(String to, String subject, String body);
}
