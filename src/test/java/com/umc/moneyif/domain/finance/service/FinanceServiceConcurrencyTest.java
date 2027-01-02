package com.umc.moneyif.domain.finance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.umc.moneyif.domain.finance.dto.FinanceProfileResponse;
import com.umc.moneyif.domain.finance.dto.FinanceProfileUpdateRequest;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** 여러 요청이 함께 커밋되는 상황이라 롤백하지 않고, 만든 회원만 직접 지운다. */
@SpringBootTest
class FinanceServiceConcurrencyTest {

    @Autowired private FinanceService service;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Long memberId;

    @BeforeEach
    void setUp() {
        memberId = memberRepository.save(Member.createLocal(null, "hash", "모아")).getMemberId();
    }

    @AfterEach
    void clean() {
        jdbcTemplate.update("delete from finance_profile where member_id = ?", memberId);
        jdbcTemplate.update("delete from member where member_id = ?", memberId);
    }

    @Test
    @DisplayName("첫 저장이 동시에 와도 프로필은 하나만 생기고 서로의 값을 지우지 않는다")
    void createsOneProfileWithoutLostUpdate() throws Exception {
        List<FinanceProfileUpdateRequest> requests = List.of(
                new FinanceProfileUpdateRequest(780_000L, null, null),
                new FinanceProfileUpdateRequest(null, 10_000L, null),
                new FinanceProfileUpdateRequest(null, null, 100_000L));
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(requests.size());
        try {
            List<Future<FinanceProfileResponse>> results = new ArrayList<>();
            for (FinanceProfileUpdateRequest request : requests) {
                results.add(executor.submit(() -> {
                    start.await();
                    return service.updateProfile(memberId, request);
                }));
            }
            start.countDown();
            for (Future<FinanceProfileResponse> result : results) {
                result.get(10, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        FinanceProfileResponse profile = service.get(memberId).profile();
        assertEquals(780_000L, profile.balance());
        assertEquals(10_000L, profile.dailyLivingCost());
        assertEquals(100_000L, profile.floorAmount());
        assertEquals(1, jdbcTemplate.queryForObject(
                "select count(*) from finance_profile where member_id = ?",
                Integer.class, memberId));
    }
}
