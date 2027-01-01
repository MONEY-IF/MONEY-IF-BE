package com.umc.moneyif.domain.auth.repository;

import com.umc.moneyif.domain.auth.entity.EmailVerificationLock;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailVerificationLockRepository
        extends JpaRepository<EmailVerificationLock, Long> {

    /**
     * 자리가 이미 있는지 본다. 잠그지 않는 조회라 다른 요청이 그 자리를 쥐고 있어도
     * 기다리지 않는다.
     */
    boolean existsByEmailAndPurpose(String email, VerificationPurpose purpose);

    /**
     * 자리를 잡는다. 다른 요청이 쥐고 있으면 기다리지 않고 바로 실패한다.
     *
     * <p>JPA의 비관적 잠금 대신 네이티브 쿼리를 쓴 이유: NOWAIT은 구현체마다
     * 힌트 값이 달라 눈으로 확인하기 어렵다. 여기서는 SQL에 그대로 적어
     * 무엇이 실행되는지 보이게 했다.
     *
     * <p>기다리지 않게 한 이유: 같은 이메일로 동시에 들어온 뒤 요청은 기다려봐야
     * 앞 요청이 방금 넣은 발급 기록 때문에 결국 1분 제한에 걸린다. 끝이 정해진
     * 기다림이고, 그동안 메일 발송(HTTP)까지 붙잡고 있게 된다.
     */
    @Query(value = "select email_verification_lock_id from email_verification_lock "
            + "where email = :email and purpose = :purpose for update nowait",
            nativeQuery = true)
    Optional<Long> acquire(@Param("email") String email, @Param("purpose") String purpose);
}
