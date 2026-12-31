package com.umc.moneyif.domain.auth.service;

import com.umc.moneyif.domain.auth.entity.EmailVerificationLock;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import com.umc.moneyif.domain.auth.repository.EmailVerificationLockRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

/**
 * 발송 요청이 잡을 자리를 만들어 둔다.
 *
 * <p>발송의 본 트랜잭션이 <b>시작되기 전에</b> 호출해야 한다. 본 트랜잭션 안에서
 * REQUIRES_NEW로 열면 요청 하나가 커넥션을 두 개 쥐게 된다. 그래서
 * {@link EmailVerificationService#send}에는 {@code @Transactional}을 붙이지 않는다.
 * 붙이는 순간 이 트랜잭션이 거기 합류해 버린다.
 *
 * <p>여기에도 {@code @Transactional}을 붙이지 않는다. 아래 중복키 예외를 트랜잭션
 * 안에서 삼키면 그 트랜잭션은 이미 롤백 전용으로 표시돼 있어, 정상 종료하려는 순간
 * UnexpectedRollbackException이 난다. 조회와 저장을 각자의 짧은 트랜잭션으로 두면
 * 실패한 INSERT만 롤백되고 나머지에 영향이 없다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmailVerificationSlotRegistry {

    private final EmailVerificationLockRepository repository;

    /**
     * 자리가 없으면 만든다. 이미 있으면 INSERT를 시도조차 하지 않는다.
     *
     * <p>있는데도 INSERT를 날리면, 중복키 검사가 그 인덱스 레코드를 읽어야 해서
     * 다른 요청이 자리를 쥐고 있는 동안 기다리게 된다. NOWAIT으로 기다림을
     * 없애 놓고 그 앞에서 기다리면 의미가 없다.
     */
    public void ensureSlot(String email, VerificationPurpose purpose) {
        if (repository.existsByEmailAndPurpose(email, purpose)) {
            return;
        }
        try {
            repository.save(EmailVerificationLock.create(email, purpose));
        } catch (DataIntegrityViolationException e) {
            // 처음 보는 이메일에 동시에 들어온 경우. 다른 요청이 먼저 만들었을 뿐이고
            // 자리가 생겼다는 목적은 달성됐으므로 그냥 넘어간다.
            log.debug("발송 자리가 이미 만들어져 있습니다. purpose={}", purpose);
        }
    }
}
