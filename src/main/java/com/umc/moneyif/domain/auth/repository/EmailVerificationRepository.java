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

    /**
     * 아직 한도에 닿지 않았고 인증 전일 때만 인증 완료로 표시한다.
     *
     * <p>엔티티를 읽어 바꾼 뒤 저장하면 안 된다. 읽은 뒤에 다른 요청이 틀린 횟수를
     * 채우면, 저장 시점에 읽어둔 옛 횟수가 행 전체와 함께 DB를 덮어 한도가 풀린다.
     * 조건과 변경을 한 문장에 넣고 바꿀 칸만 바꾼다.
     *
     * @return 바꾼 행 수. 0이면 그사이 한도가 찼거나 다른 요청이 먼저 인증했다
     */
    @Modifying
    @Query("update EmailVerification e set e.verifiedAt = :now, e.updatedAt = :now "
            + "where e.emailVerificationId = :id "
            + "and e.attemptCount < :maxAttempts and e.verifiedAt is null")
    int markVerified(@Param("id") Long id, @Param("maxAttempts") int maxAttempts,
            @Param("now") LocalDateTime now);

    /**
     * 지금 DB 기준으로 인증을 마쳤는지.
     *
     * <p>엔티티를 다시 조회하면 안 된다. open-in-view가 요청 내내 같은 영속성 컨텍스트를
     * 쥐고 있어, 같은 행을 다시 읽어도 처음 읽은 옛 엔티티가 그대로 돌아온다. 엔티티가
     * 아닌 값을 조회하면 매번 DB를 본다.
     */
    boolean existsByEmailVerificationIdAndVerifiedAtIsNotNull(Long id);
}
