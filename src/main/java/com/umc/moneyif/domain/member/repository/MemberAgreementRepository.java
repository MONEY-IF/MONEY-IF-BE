package com.umc.moneyif.domain.member.repository;

import com.umc.moneyif.domain.member.entity.MemberAgreement;
import jakarta.persistence.LockModeType;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberAgreementRepository extends JpaRepository<MemberAgreement, Long> {

    List<MemberAgreement> findAllByMemberMemberId(Long memberId);

    /**
     * 잠금 조회. 일반 조회와 달리 트랜잭션의 스냅숏이 아니라 커밋된 최신 행을 읽는다.
     *
     * <p>호출하는 쪽 트랜잭션이 앞서 다른 조회를 했다면, 일반 조회는 그 시점의 스냅숏을
     * 봐서 그사이 다른 요청이 넣은 행을 못 본다. 그러면 있는 행을 또 넣으려다 유니크
     * 위반이 난다.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from MemberAgreement a where a.member.memberId = :memberId")
    List<MemberAgreement> findAllByMemberIdForUpdate(@Param("memberId") Long memberId);
}
