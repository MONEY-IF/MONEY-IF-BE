package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 틀린 횟수만 별도 트랜잭션으로 올린다.
 *
 * <p>인증 실패는 예외로 알리는데, 같은 트랜잭션에서 올리면 그 예외 때문에 증가분까지
 * 같이 사라진다. 그러면 몇 번을 틀려도 횟수가 0에 머물러 5회 제한이 동작하지 않는다.
 * 그래서 REQUIRES_NEW로 먼저 커밋하고, 호출한 쪽이 예외를 던진다.
 *
 * <p>한도 검사도 이 UPDATE가 같이 한다. 호출한 쪽이 미리 읽어둔 횟수로 판단하면
 * 동시 요청에서 같은 값을 보고 모두 통과하므로, 올라갔는지 여부를 돌려받아
 * 그것으로 초과를 판정한다.
 *
 * <p>별도 빈으로 둔 이유: 같은 클래스 안에서 부르면 프록시를 거치지 않아
 * REQUIRES_NEW가 적용되지 않는다.
 */
@Component
@RequiredArgsConstructor
public class VerificationAttemptRecorder {

    private final EmailVerificationRepository repository;
    private final Clock clock;

    /**
     * @return 횟수를 올렸으면 true. 이미 한도를 채워 올리지 못했으면 false
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean record(Long emailVerificationId, int maxAttempts) {
        int updated = repository.increaseAttemptCount(
                emailVerificationId, maxAttempts, LocalDateTime.now(clock));
        return updated > 0;
    }
}
