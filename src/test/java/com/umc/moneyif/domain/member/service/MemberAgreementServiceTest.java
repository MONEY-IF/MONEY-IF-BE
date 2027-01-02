package com.umc.moneyif.domain.member.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.member.dto.AgreementRequest;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.entity.TermsType;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** 카카오 약관 화면처럼 회원이 이미 있는 상태에서 약관만 저장하는 경우. 실제 DB에 붙는다. */
@SpringBootTest
class MemberAgreementServiceTest {

    private static final String EMAIL = "agreement-test@moneyif.test";

    @Autowired private MemberAgreementService agreementService;
    @Autowired private MemberRepository memberRepository;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private Clock clock;

    private Long memberId;

    @BeforeEach
    void setUp() {
        clean();
        memberId = memberRepository.save(Member.createKakao("kakao-agreement-test", EMAIL, null))
                .getMemberId();
    }

    @AfterEach
    void clean() {
        jdbcTemplate.update("""
                delete from member_agreement
                where member_id in (select member_id from member where email = ?)""", EMAIL);
        jdbcTemplate.update("delete from member where email = ?", EMAIL);
    }

    private static List<AgreementRequest> agreements(boolean notification) {
        return List.of(
                new AgreementRequest(TermsType.AGE_14, true),
                new AgreementRequest(TermsType.SERVICE, true),
                new AgreementRequest(TermsType.PRIVACY, true),
                new AgreementRequest(TermsType.NOTIFICATION, notification));
    }

    private int rows() {
        return jdbcTemplate.queryForObject(
                "select count(*) from member_agreement where member_id = ?", Integer.class, memberId);
    }

    @Test
    @DisplayName("같은 회원으로 동시에 두 번 저장해도 예외 없이 약관마다 한 행만 남는다")
    void savesOnceUnderConcurrentCalls() throws Exception {
        int threads = 2;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Throwable> failures = new CopyOnWriteArrayList<>();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (int i = 0; i < threads; i++) {
                pool.submit(() -> {
                    ready.countDown();
                    try {
                        start.await();
                        agreementService.agree(memberId, agreements(false), LocalDateTime.now(clock));
                    } catch (Throwable t) {
                        failures.add(t);
                    }
                });
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));
        } finally {
            pool.shutdownNow();
        }

        assertTrue(failures.isEmpty(), "동시 저장에서 예외: " + failures);
        assertEquals(4, rows());
    }

    @Test
    @DisplayName("다시 저장하면 행을 늘리지 않고 동의 여부만 바꾸며, 처음 동의한 시각은 유지한다")
    void updatesInPlace() {
        LocalDateTime first = LocalDateTime.now(clock).minusDays(1).withNano(0);
        agreementService.agree(memberId, agreements(false), first);
        agreementService.agree(memberId, agreements(true), first.plusDays(1));

        assertEquals(4, rows());
        assertEquals(first, jdbcTemplate.queryForObject("""
                select agreed_at from member_agreement
                where member_id = ? and terms_type = 'SERVICE'""", LocalDateTime.class, memberId));
        assertEquals(first.plusDays(1), jdbcTemplate.queryForObject("""
                select agreed_at from member_agreement
                where member_id = ? and terms_type = 'NOTIFICATION' and is_agreed = true""",
                LocalDateTime.class, memberId));
    }
}
