package com.umc.moneyif.domain.guide.repository;

import com.umc.moneyif.domain.guide.entity.GuideProgress;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GuideProgressRepository extends JpaRepository<GuideProgress, Long> {

    // 일반 조회이며, 완료 처리·보상 지급의 동시 요청 제어는 서비스에서 처리한다.
    Optional<GuideProgress> findByMember_MemberId(Long memberId);
}
