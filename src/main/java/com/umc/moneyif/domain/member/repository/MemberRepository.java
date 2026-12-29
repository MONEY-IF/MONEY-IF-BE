package com.umc.moneyif.domain.member.repository;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.entity.Provider;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByMemberId(Long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.memberId = :memberId")
    Optional<Member> findByMemberIdForUpdate(@Param("memberId") Long memberId);

    // 탈퇴 시 email과 provider_id를 비우므로, 아래 조회는 탈퇴 회원을 자연히 제외한다.

    Optional<Member> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<Member> findByProviderAndProviderId(Provider provider, String providerId);
}
