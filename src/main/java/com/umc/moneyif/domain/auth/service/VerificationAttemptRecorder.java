package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 틀린 횟수를 올린다.
 *
 * <p>인증 실패는 예외로 알리므로, 횟수가 그 예외와 함께 롤백되면 안 된다.
 * 확인(confirm)에는 트랜잭션이 없어서 여기서 연 트랜잭션이 메서드를 빠져나갈 때
 * 바로 커밋되고, 호출한 쪽은 그다음에 예외를 던진다.
 *
 * <p>예전에는 confirm 트랜잭션 안에서 REQUIRES_NEW로 열었다. 그러면 요청 하나가
 * 커넥션을 두 개 쥐고, 풀 크기만큼 동시에 틀리면 모두가 두 번째 커넥션을 기다리다
 * 시간이 초과됐다. confirm에 {@code @Transactional}을 다시 붙이면 둘 중 하나가
 * 돌아온다. REQUIRES_NEW를 두면 커넥션 고갈, 없애면 횟수가 롤백된다.
 *
 * <p>한도 검사도 이 UPDATE가 같이 한다. 미리 읽어둔 횟수로 판단하면 동시 요청이
 * 같은 값을 보고 모두 통과하므로, 올라갔는지 여부를 돌려받아 초과를 판정한다.
 *
 * <p>별도 빈으로 둔 이유: 같은 클래스 안에서 부르면 프록시를 거치지 않아
 * 트랜잭션이 적용되지 않는다.
 */
@Component
@RequiredArgsConstructor
public class VerificationAttemptRecorder {

    private final EmailVerificationRepository repository;
    private final Clock clock;

    /**
     * @return 횟수를 올렸으면 true. 이미 한도를 채워 올리지 못했으면 false
     */
    @Transactional
    public boolean record(Long emailVerificationId, int maxAttempts) {
        int updated = repository.increaseAttemptCount(
                emailVerificationId, maxAttempts, LocalDateTime.now(clock));
        return updated > 0;
    }
}
