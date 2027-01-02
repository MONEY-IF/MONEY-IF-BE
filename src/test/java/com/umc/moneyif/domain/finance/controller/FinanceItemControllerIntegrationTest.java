package com.umc.moneyif.domain.finance.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.umc.moneyif.domain.auth.jwt.JwtProvider;
import com.umc.moneyif.domain.finance.entity.FixedExpense;
import com.umc.moneyif.domain.finance.entity.Income;
import com.umc.moneyif.domain.finance.entity.PlannedExpense;
import com.umc.moneyif.domain.member.entity.Member;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDate;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** 인증부터 DB까지 실제 요청으로 확인한다. 저장한 데이터는 테스트가 끝나면 롤백한다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FinanceItemControllerIntegrationTest {

    private static final String INCOMES = "/api/finance/incomes";
    private static final String FIXED = "/api/finance/fixed-expenses";
    private static final String PLANNED = "/api/finance/planned-expenses";

    @Autowired private MockMvc mvc;
    @Autowired private JwtProvider jwtProvider;
    @Autowired private EntityManager entityManager;
    @Autowired private Clock clock;

    private Member member;
    private Member otherMember;
    private LocalDate today;

    @BeforeEach
    void setUp() {
        member = Member.createLocal(null, "hash", "모아");
        otherMember = Member.createLocal(null, "hash", "다른모아");
        entityManager.persist(member);
        entityManager.persist(otherMember);
        entityManager.flush();
        today = LocalDate.now(clock);
    }

    @Test
    @DisplayName("들어오는 돈을 추가, 수정, 삭제한다")
    void handlesIncome() throws Exception {
        send(post(INCOMES), "{\"name\": \"알바비\", \"amount\": 700000, \"dayOfMonth\": 31}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("GLOBAL_201"))
                .andExpect(jsonPath("$.data.name").value("알바비"))
                .andExpect(jsonPath("$.data.amount").value(700_000))
                .andExpect(jsonPath("$.data.dayOfMonth").value(31))
                .andExpect(jsonPath("$.data.isPrimary").value(false));
        Long id = onlyOne(Income.class).getIncomeId();

        send(patch(INCOMES + "/" + id), "{\"amount\": 800000}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.name").value("알바비"))
                .andExpect(jsonPath("$.data.amount").value(800_000))
                .andExpect(jsonPath("$.data.dayOfMonth").value(31));
        assertEquals(800_000L, onlyOne(Income.class).getAmount());

        expectDeleted(INCOMES + "/" + id);
        assertEquals(0, count(Income.class));
    }

    @Test
    @DisplayName("고정지출을 추가, 수정, 삭제한다")
    void handlesFixedExpense() throws Exception {
        send(post(FIXED), "{\"name\": \"월세\", \"amount\": 500000, \"dayOfMonth\": 25}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("월세"))
                .andExpect(jsonPath("$.data.isPrimary").doesNotExist());
        Long id = onlyOne(FixedExpense.class).getFixedExpenseId();

        send(patch(FIXED + "/" + id), "{\"name\": null, \"dayOfMonth\": 1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.name").value("월세"))
                .andExpect(jsonPath("$.data.amount").value(500_000))
                .andExpect(jsonPath("$.data.dayOfMonth").value(1));
        assertEquals(1, onlyOne(FixedExpense.class).getDayOfMonth());

        expectDeleted(FIXED + "/" + id);
        assertEquals(0, count(FixedExpense.class));
    }

    @Test
    @DisplayName("예정지출을 추가, 수정, 삭제하고 오늘 날짜도 받는다")
    void handlesPlannedExpense() throws Exception {
        send(post(PLANNED), "{\"amount\": 50000, \"plannedDate\": \"" + today + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value(nullValue()))
                .andExpect(jsonPath("$.data.plannedDate").value(today.toString()));
        Long id = onlyOne(PlannedExpense.class).getPlannedExpenseId();

        String later = today.plusDays(10).toString();
        send(patch(PLANNED + "/" + id), "{\"name\": \"선물\", \"plannedDate\": \"" + later + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.name").value("선물"))
                .andExpect(jsonPath("$.data.amount").value(50_000))
                .andExpect(jsonPath("$.data.plannedDate").value(later));
        assertEquals(today.plusDays(10), onlyOne(PlannedExpense.class).getPlannedDate());

        expectDeleted(PLANNED + "/" + id);
        assertEquals(0, count(PlannedExpense.class));
    }

    @Test
    @DisplayName("1원과 10억 원, 50자 이름까지 저장된다")
    void acceptsBoundaries() throws Exception {
        for (long amount : new long[] {1, 1_000_000_000}) {
            for (String path : new String[] {INCOMES, FIXED, PLANNED}) {
                send(post(path), body(path, "\"" + "가".repeat(50) + "\"", String.valueOf(amount)))
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.data.amount").value(amount));
            }
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {INCOMES, FIXED, PLANNED})
    @DisplayName("이름은 비워도 저장되고, 빈 문자열을 보내면 지워진다")
    void allowsEmptyName(String path) throws Exception {
        send(post(path), body(path, "\" \"", "1000"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value(nullValue()));

        Long id = saveItem(path, member);
        send(patch(path + "/" + id), "{\"name\": \"\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(nullValue()))
                .andExpect(jsonPath("$.data.amount").value(1_000));
    }

    @ParameterizedTest
    @MethodSource("invalidBodies")
    @DisplayName("잘못된 값은 추가와 수정 모두 400 오류가 나고 저장되지 않는다")
    void rejectsInvalidValues(String path, String field, String value) throws Exception {
        Long id = saveItem(path, member);

        // 다른 칸은 올바르게 채워, 확인하려는 값 때문에 막히는지 본다.
        String dateField = path.equals(PLANNED) ? "plannedDate" : "dayOfMonth";
        String date = path.equals(PLANNED) ? "\"" + today + "\"" : "10";
        String create = "{\"name\": %s, \"amount\": %s, \"%s\": %s}".formatted(
                field.equals("name") ? value : "\"이름\"", field.equals("amount") ? value : "1000",
                dateField, field.equals(dateField) ? value : date);
        send(post(path), create).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("GLOBAL_400_2"));
        if (!value.equals("null")) {
            send(patch(path + "/" + id), "{\"" + field + "\": " + value + "}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("GLOBAL_400_2"));
        }

        assertEquals(1, count(type(path)));
    }

    static Stream<Arguments> invalidBodies() {
        String longName = "\"" + "가".repeat(51) + "\"";
        return Stream.of(INCOMES, FIXED, PLANNED).flatMap(path -> Stream.concat(
                Stream.of(
                        Arguments.of(path, "name", longName),
                        Arguments.of(path, "amount", "null"),
                        Arguments.of(path, "amount", "0"),
                        Arguments.of(path, "amount", "-1"),
                        Arguments.of(path, "amount", "1000000001"),
                        Arguments.of(path, "amount", "\"만원\"")),
                path.equals(PLANNED)
                        ? Stream.of(
                                Arguments.of(path, "plannedDate", "null"),
                                Arguments.of(path, "plannedDate", "\"2099-02-30\""),
                                // 시각이 붙은 값은 시간대 때문에 하루 앞당겨 저장될 수 있다.
                                Arguments.of(path, "plannedDate",
                                        "\"2099-01-31T15:00:00.000Z\""),
                                Arguments.of(path, "plannedDate", "\"+10000-01-01\""))
                        : Stream.of(
                                Arguments.of(path, "dayOfMonth", "null"),
                                Arguments.of(path, "dayOfMonth", "0"),
                                Arguments.of(path, "dayOfMonth", "32"))));
    }

    @Test
    @DisplayName("지난 날짜의 예정지출은 추가와 수정 모두 FINANCE_400_2 오류가 난다")
    void rejectsPastPlannedDate() throws Exception {
        Long id = saveItem(PLANNED, member);
        String body = "{\"amount\": 1000, \"plannedDate\": \"" + today.minusDays(1) + "\"}";

        send(post(PLANNED), body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FINANCE_400_2"));
        send(patch(PLANNED + "/" + id), body).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("FINANCE_400_2"));

        assertEquals(today, onlyOne(PlannedExpense.class).getPlannedDate());
    }

    @ParameterizedTest
    @ValueSource(strings = {INCOMES, FIXED, PLANNED})
    @DisplayName("다른 회원의 항목과 없는 항목은 수정도 삭제도 못 하고 404 오류가 난다")
    void rejectsOthersItem(String path) throws Exception {
        Long othersId = saveItem(path, otherMember);

        for (Long id : new Long[] {othersId, Long.MAX_VALUE}) {
            send(patch(path + "/" + id), "{\"amount\": 1}").andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("FINANCE_404_1"));
            send(delete(path + "/" + id), "").andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("FINANCE_404_1"));
        }
        entityManager.flush();
        entityManager.clear();
        assertEquals(1_000L, entityManager.createQuery(
                "select e.amount from " + type(path).getSimpleName() + " e where e.member = :owner",
                Long.class).setParameter("owner", otherMember).getSingleResult());
    }

    @ParameterizedTest
    @ValueSource(strings = {INCOMES, FIXED, PLANNED})
    @DisplayName("토큰이 없으면 401 오류가 난다")
    void rejectsMissingToken(String path) throws Exception {
        for (MockHttpServletRequestBuilder request : new MockHttpServletRequestBuilder[] {
                post(path), patch(path + "/1"), delete(path + "/1")}) {
            mvc.perform(request.contentType(MediaType.APPLICATION_JSON)
                    .content(body(path, "null", "1000"))).andExpect(status().isUnauthorized());
        }
    }

    @Test
    @DisplayName("요청에 isPrimary를 넣어도 대표 수입은 하나로 유지된다")
    void keepsOnePrimaryIncome() throws Exception {
        Income primary = Income.builder().member(member).dayOfMonth(10).primary(true).build();
        entityManager.persist(primary);

        send(post(INCOMES), "{\"amount\": 1000, \"dayOfMonth\": 5, \"isPrimary\": true}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.isPrimary").value(false));
        Long added = entityManager.createQuery("select i.incomeId from Income i "
                        + "where i.member = :member and i.primary = false", Long.class)
                .setParameter("member", member).getSingleResult();
        send(patch(INCOMES + "/" + added), "{\"isPrimary\": true, \"primary\": true}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.isPrimary").value(false));
        // 온보딩에서 날짜만 받은 대표 수입에 금액을 채워도 대표 그대로다.
        send(patch(INCOMES + "/" + primary.getIncomeId()), "{\"amount\": 700000, \"isPrimary\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(700_000))
                .andExpect(jsonPath("$.data.isPrimary").value(true));

        entityManager.flush();
        entityManager.clear();
        assertEquals(primary.getIncomeId(), entityManager.createQuery(
                        "select i.incomeId from Income i "
                                + "where i.member = :member and i.primary = true", Long.class)
                .setParameter("member", member).getSingleResult());
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String body)
            throws Exception {
        return mvc.perform(request
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + jwtProvider.issueAccessToken(member.getMemberId()))
                .contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private void expectDeleted(String url) throws Exception {
        send(delete(url), "").andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("GLOBAL_200"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    private String body(String path, String name, String amount) {
        return "{\"name\": " + name + ", \"amount\": " + amount + (path.equals(PLANNED)
                ? ", \"plannedDate\": \"" + today + "\"}" : ", \"dayOfMonth\": 10}");
    }

    private Class<?> type(String path) {
        return switch (path) {
            case INCOMES -> Income.class;
            case FIXED -> FixedExpense.class;
            default -> PlannedExpense.class;
        };
    }

    private Long saveItem(String path, Member owner) {
        Object item = switch (path) {
            case INCOMES -> Income.builder().member(owner).name("이름").amount(1_000L)
                    .dayOfMonth(10).primary(false).build();
            case FIXED -> FixedExpense.builder().member(owner).name("이름").amount(1_000L)
                    .dayOfMonth(10).build();
            default -> PlannedExpense.builder().member(owner).name("이름").amount(1_000L)
                    .plannedDate(today).build();
        };
        entityManager.persist(item);
        return (Long) entityManager.getEntityManagerFactory()
                .getPersistenceUnitUtil().getIdentifier(item);
    }

    /** DB에 저장된 값을 확인하도록 영속성 컨텍스트를 비우고 다시 읽는다. */
    private <T> T onlyOne(Class<T> type) {
        entityManager.flush();
        entityManager.clear();
        return entityManager.createQuery("select e from " + type.getSimpleName()
                        + " e where e.member.memberId = :memberId", type)
                .setParameter("memberId", member.getMemberId()).getSingleResult();
    }

    private long count(Class<?> type) {
        entityManager.flush();
        entityManager.clear();
        return entityManager.createQuery("select count(e) from " + type.getSimpleName()
                        + " e where e.member.memberId = :memberId", Long.class)
                .setParameter("memberId", member.getMemberId()).getSingleResult();
    }
}
