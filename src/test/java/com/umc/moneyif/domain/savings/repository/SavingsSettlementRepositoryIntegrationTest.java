package com.umc.moneyif.domain.savings.repository;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.moa.entity.MoaStatus;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsSettlement;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class SavingsSettlementRepositoryIntegrationTest {

    @Autowired
    private SavingsSettlementRepository repository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void findsOnlyTheOwnersSettlementHistoryIncludingZeroExperienceSettlement() {
        Member owner = member();
        Member other = member();
        SavingsPeriod period = SavingsPeriod.builder()
                .member(owner)
                .baseAmount(300000L)
                .targetAmount(300000L)
                .periodStartDate(LocalDate.of(2026, 12, 26))
                .periodEndDate(LocalDate.of(2027, 1, 25))
                .build();
        entityManager.persist(period);

        assertFalse(repository.existsBySavingsPeriod_Member_MemberId(owner.getMemberId()));

        entityManager.persist(SavingsSettlement.builder()
                .savingsPeriod(period)
                .targetAmount(300000L)
                .savedAmount(0L)
                .achievementRate(BigDecimal.ZERO)
                .experienceAmount(BigDecimal.ZERO)
                .statusBefore(MoaStatus.HEALTHY)
                .statusAfter(MoaStatus.HEALTHY)
                .settledAt(LocalDate.of(2027, 1, 26).atStartOfDay())
                .build());
        Long ownerId = owner.getMemberId();
        Long otherId = other.getMemberId();
        entityManager.flush();
        entityManager.clear();

        assertTrue(repository.existsBySavingsPeriod_Member_MemberId(ownerId));
        assertFalse(repository.existsBySavingsPeriod_Member_MemberId(otherId));
    }

    private Member member() {
        Member member = Member.createLocal(UUID.randomUUID() + "@example.com", "test-hash", "settlement");
        entityManager.persist(member);
        return member;
    }
}
