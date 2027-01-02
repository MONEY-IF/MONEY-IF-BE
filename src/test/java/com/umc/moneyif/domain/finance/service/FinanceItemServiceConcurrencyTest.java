package com.umc.moneyif.domain.finance.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.umc.moneyif.domain.finance.dto.MonthlyItemCreateRequest;
import com.umc.moneyif.domain.finance.dto.MonthlyItemUpdateRequest;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.exception.FinanceErrorCode;
import com.umc.moneyif.domain.finance.repository.IncomeRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.global.exception.BaseException;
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
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/** 여러 요청이 함께 커밋되는 상황이라 롤백하지 않고, 만든 회원만 직접 지운다. */
@SpringBootTest
class FinanceItemServiceConcurrencyTest {

    @Autowired private FinanceItemService service;
    @Autowired private MemberRepository memberRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private JdbcTemplate jdbcTemplate;

    private Long memberId;
    private Long incomeId;

    @BeforeEach
    void setUp() {
        memberId = memberRepository.save(Member.createLocal(null, "hash", "모아")).getMemberId();
        incomeId = service.addIncome(memberId, new MonthlyItemCreateRequest("전", 1L, 1)).id();
    }

    @AfterEach
    void clean() {
        jdbcTemplate.update("delete from income where member_id = ?", memberId);
        jdbcTemplate.update("delete from member where member_id = ?", memberId);
    }

    @RepeatedTest(5)
    @DisplayName("한 항목의 서로 다른 값을 동시에 고쳐도 모두 저장된다")
    void keepsConcurrentUpdates() throws Exception {
        List<String> results = runTogether(List.of(
                () -> service.updateIncome(memberId, incomeId,
                        new MonthlyItemUpdateRequest("후", null, null)),
                () -> service.updateIncome(memberId, incomeId,
                        new MonthlyItemUpdateRequest(null, 2L, null)),
                () -> service.updateIncome(memberId, incomeId,
                        new MonthlyItemUpdateRequest(null, null, 2))));

        assertEquals(List.of("OK", "OK", "OK"), results);
        Income saved = incomeRepository.findById(incomeId).orElseThrow();
        assertEquals("후", saved.getName());
        assertEquals(2L, saved.getAmount());
        assertEquals(2, saved.getDayOfMonth());
    }

    @RepeatedTest(5)
    @DisplayName("같은 항목을 동시에 지우면 하나만 성공하고 나머지는 404 오류가 난다")
    void deletesOnce() throws Exception {
        Runnable delete = () -> service.deleteIncome(memberId, incomeId);

        List<String> results = runTogether(List.of(delete, delete, delete));

        String notFound = FinanceErrorCode.ITEM_NOT_FOUND.getCode();
        assertEquals(List.of(notFound, notFound, "OK"), results.stream().sorted().toList());
    }

    private List<String> runTogether(List<Runnable> requests) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(requests.size());
        try {
            List<Future<String>> futures = new ArrayList<>();
            for (Runnable request : requests) {
                futures.add(executor.submit(() -> {
                    start.await();
                    try {
                        request.run();
                        return "OK";
                    } catch (BaseException e) {
                        return e.getBaseResponseCode().getCode();
                    }
                }));
            }
            start.countDown();
            List<String> results = new ArrayList<>();
            for (Future<String> future : futures) {
                results.add(future.get(10, TimeUnit.SECONDS));
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }
}
