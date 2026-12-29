package com.umc.moneyif.domain.member.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.domain.member.repository.MemberRepository;
import jakarta.persistence.EntityManager;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class MemberTest {

    @Autowired private MemberRepository memberRepository;
    @Autowired private EntityManager entityManager;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private Clock clock;

    @Test
    @DisplayName("이메일 회원은 password가 차고 provider_id는 비어 있다")
    void savesLocalMember() {
        Member saved = memberRepository.saveAndFlush(
                Member.createLocal("rio@test.com", "{bcrypt}hashed", "리오"));
        entityManager.clear();

        Member found = memberRepository.findById(saved.getMemberId()).orElseThrow();
        assertEquals("rio@test.com", found.getEmail());
        assertEquals("{bcrypt}hashed", found.getPassword());
        assertEquals("리오", found.getNickname());
        assertEquals(Provider.LOCAL, found.getProvider());
        assertNull(found.getProviderId());
        assertNull(found.getWithdrawnAt());
        assertFalse(found.isWithdrawn());
    }

    @Test
    @DisplayName("카카오 회원은 provider_id가 차고 password는 비어 있다")
    void savesKakaoMember() {
        Member saved = memberRepository.saveAndFlush(
                Member.createKakao("4213887766", "kakao@test.com", "카카오리오"));
        entityManager.clear();

        Member found = memberRepository.findById(saved.getMemberId()).orElseThrow();
        assertEquals(Provider.KAKAO, found.getProvider());
        assertEquals("4213887766", found.getProviderId());
        assertNull(found.getPassword());
    }

    @Test
    @DisplayName("provider는 DB에 영문 문자열로 저장된다")
    void storesProviderAsEnglishString() {
        Member saved = memberRepository.saveAndFlush(
                Member.createKakao("9999", null, "무이메일"));
        entityManager.flush();

        String raw = jdbcTemplate.queryForObject(
                "SELECT provider FROM member WHERE member_id = ?",
                String.class, saved.getMemberId());
        assertEquals("KAKAO", raw);
    }

    @Test
    @DisplayName("created_at과 updated_at이 한국 시각으로 자동 기록된다")
    void fillsAuditTimesInKoreanTime() {
        LocalDateTime before = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        Member saved = memberRepository.saveAndFlush(
                Member.createLocal("audit@test.com", "hash", "감사"));
        entityManager.clear();

        Member found = memberRepository.findById(saved.getMemberId()).orElseThrow();
        LocalDateTime after = LocalDateTime.now(clock);
        assertNotNull(found.getCreatedAt());
        assertNotNull(found.getUpdatedAt());
        assertFalse(found.getCreatedAt().isBefore(before),
                "created_at이 한국 시각보다 과거입니다: " + found.getCreatedAt());
        assertFalse(found.getCreatedAt().isAfter(after),
                "created_at이 한국 시각보다 미래입니다: " + found.getCreatedAt());
    }

    @Test
    @DisplayName("같은 이메일로는 두 번 가입할 수 없다")
    void rejectsDuplicateEmail() {
        memberRepository.saveAndFlush(Member.createLocal("dup@test.com", "hash", "먼저"));
        assertThrows(DataIntegrityViolationException.class, () ->
                memberRepository.saveAndFlush(Member.createLocal("dup@test.com", "hash2", "나중")));
    }

    @Test
    @DisplayName("같은 카카오 회원번호로는 두 번 가입할 수 없다")
    void rejectsDuplicateProviderId() {
        memberRepository.saveAndFlush(Member.createKakao("777", "k1@test.com", "먼저"));
        assertThrows(DataIntegrityViolationException.class, () ->
                memberRepository.saveAndFlush(Member.createKakao("777", "k2@test.com", "나중")));
    }

    @Test
    @DisplayName("이메일이 없는 카카오 회원은 여러 명 존재할 수 있다")
    void allowsMultipleKakaoMembersWithoutEmail() {
        memberRepository.saveAndFlush(Member.createKakao("1001", null, "A"));
        memberRepository.saveAndFlush(Member.createKakao("1002", null, "B"));
        entityManager.flush();

        Long count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM member WHERE email IS NULL", Long.class);
        assertEquals(2L, count);
    }

    @Test
    @DisplayName("이메일과 카카오 회원번호로 조회할 수 있다")
    void findsByEmailAndProviderId() {
        memberRepository.saveAndFlush(Member.createLocal("find@test.com", "hash", "찾기"));
        memberRepository.saveAndFlush(Member.createKakao("5050", "kfind@test.com", "카찾기"));
        entityManager.clear();

        assertTrue(memberRepository.existsByEmail("find@test.com"));
        assertFalse(memberRepository.existsByEmail("none@test.com"));
        assertTrue(memberRepository.findByEmail("find@test.com").isPresent());

        Optional<Member> kakao =
                memberRepository.findByProviderAndProviderId(Provider.KAKAO, "5050");
        assertTrue(kakao.isPresent());
        assertEquals("카찾기", kakao.get().getNickname());

        assertTrue(memberRepository
                .findByProviderAndProviderId(Provider.LOCAL, "5050").isEmpty());
    }

    @Test
    @DisplayName("닉네임은 10자까지 저장된다")
    void storesNicknameUpToTenCharacters() {
        Member saved = memberRepository.saveAndFlush(
                Member.createLocal("nick@test.com", "hash", "가나다라마바사아자차"));
        entityManager.clear();
        assertEquals("가나다라마바사아자차",
                memberRepository.findById(saved.getMemberId()).orElseThrow().getNickname());
    }
}
