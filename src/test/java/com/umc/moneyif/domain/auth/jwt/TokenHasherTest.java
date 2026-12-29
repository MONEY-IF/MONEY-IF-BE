package com.umc.moneyif.domain.auth.jwt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TokenHasherTest {

    private final TokenHasher hasher = new TokenHasher();

    @Test
    @DisplayName("해시는 소문자 hex 64자다")
    void producesSixtyFourHexCharacters() {
        String hashed = hasher.hash("some.jwt.token");
        assertEquals(64, hashed.length());
        assertTrue(hashed.matches("[0-9a-f]{64}"), "실제 값: " + hashed);
    }

    @Test
    @DisplayName("같은 입력에는 항상 같은 결과가 나온다")
    void isDeterministic() {
        assertEquals(hasher.hash("same.token"), hasher.hash("same.token"));
    }

    @Test
    @DisplayName("입력이 다르면 결과도 다르다")
    void differsForDifferentInput() {
        assertNotEquals(hasher.hash("token.a"), hasher.hash("token.b"));
    }

    @Test
    @DisplayName("알려진 SHA-256 값과 일치한다")
    void matchesKnownVector() {
        // echo -n "abc" | sha256sum
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                hasher.hash("abc"));
    }

    @Test
    @DisplayName("앞자리가 0인 바이트도 두 자리로 채운다")
    void padsLeadingZeroBytes() {
        // SHA-256("f") = 252f10c8...  앞바이트가 0x25라 자리수 문제가 드러나는 입력들을 섞어 확인한다.
        for (String input : new String[]{"a", "b", "c", "d", "e", "f", "0", "1", ""}) {
            assertEquals(64, hasher.hash(input).length(), "입력값: " + input);
        }
    }
}
