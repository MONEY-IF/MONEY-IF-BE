package com.umc.moneyif.domain.moa.repository;

import com.umc.moneyif.domain.moa.entity.Moa;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MoaRepository extends JpaRepository<Moa, Long> {

    // 회원의 모아를 일반 조회한다. 잔액 변경 시 동시 요청 제어는 호출하는 서비스에서 처리한다.
    Optional<Moa> findByMember_MemberId(Long memberId);
}
