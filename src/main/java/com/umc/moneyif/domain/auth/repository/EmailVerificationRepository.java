package com.umc.moneyif.domain.auth.repository;

import com.umc.moneyif.domain.auth.entity.EmailVerification;
import com.umc.moneyif.domain.auth.entity.VerificationPurpose;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailVerificationRepository extends JpaRepository<EmailVerification, Long> {

    /** 가장 최근 발급분. 재발송하면 이전 번호는 이 조회에서 밀려나 더 이상 쓸 수 없다. */
    Optional<EmailVerification> findFirstByEmailAndPurposeOrderByCreatedAtDescEmailVerificationIdDesc(
            String email, VerificationPurpose purpose);

    /** 24시간 발송 횟수. 발송에 실패한 건은 롤백되어 여기에 잡히지 않는다. */
    long countByEmailAndPurposeAndCreatedAtAfter(
            String email, VerificationPurpose purpose, LocalDateTime from);

    /**
     * 아직 한도에 닿지 않았을 때만 틀린 횟수를 1 올린다.
     *
     * <p>한도 검사를 조건절에 넣어 검사와 증가를 한 문장으로 묶었다. 먼저 읽고
     * 나서 올리면, 같은 번호로 동시에 틀린 요청들이 같은 횟수를 읽고 모두 통과해
     * 허용된 횟수보다 많이 시도할 수 있다.
     *
     * @return 올린 행 수. 0이면 이미 한도를 채운 번호다
     */
    @Modifying
    @Query("update EmailVerification e set e.attemptCount = e.attemptCount + 1, "
            + "e.updatedAt = :now where e.emailVerificationId = :id "
            + "and e.attemptCount < :maxAttempts")
    int increaseAttemptCount(@Param("id") Long id, @Param("maxAttempts") int maxAttempts,
            @Param("now") LocalDateTime now);
}
