package com.umc.moneyif.domain.auth.repository;

import com.umc.moneyif.domain.auth.entity.RefreshToken;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** 재발급·로그아웃에서 쓴다. 받은 토큰을 해시해서 넘겨야 한다. */
    Optional<RefreshToken> findByTokenHash(String tokenHash);
}
