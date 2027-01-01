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
     * 틀린 횟수를 1 올린다. 읽고 더하는 방식이 아니라 UPDATE 한 번으로 처리해,
     * 같은 번호에 동시에 틀린 요청이 들어와도 횟수가 누락되지 않는다.
     */
    @Modifying
    @Query("update EmailVerification e set e.attemptCount = e.attemptCount + 1, "
            + "e.updatedAt = :now where e.emailVerificationId = :id")
    void increaseAttemptCount(@Param("id") Long id, @Param("now") LocalDateTime now);
}
