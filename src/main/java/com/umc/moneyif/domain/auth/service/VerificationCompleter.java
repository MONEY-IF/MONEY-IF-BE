package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.repository.EmailVerificationRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 맞는 번호가 들어왔을 때 인증 완료로 표시한다.
 *
 * <p>확인(confirm)이 트랜잭션 없이 돌기 때문에, 수정 쿼리를 실행할 트랜잭션을
 * 여기서 연다. 같은 클래스 안에서 부르면 프록시를 거치지 않아 트랜잭션이 적용되지
 * 않으므로 별도 빈으로 둔다. {@link VerificationAttemptRecorder}와 같은 이유다.
 */
@Component
@RequiredArgsConstructor
public class VerificationCompleter {

    private final EmailVerificationRepository repository;

    /**
     * @return 인증 완료로 표시했으면 true. 그사이 한도가 찼거나 먼저 인증됐으면 false
     */
    @Transactional
    public boolean complete(Long emailVerificationId, int maxAttempts, LocalDateTime now) {
        return repository.markVerified(emailVerificationId, maxAttempts, now) > 0;
    }
}
