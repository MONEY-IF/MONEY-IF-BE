package com.umc.moneyif.global.response;

import static org.junit.jupiter.api.Assertions.assertFalse;

import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;

class BaseResponseTest {

    @Test
    @ResourceLock("java.util.TimeZone.default")
    void returnsKoreanTimestampWhenJvmUsesUtc() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            ZoneId seoul = ZoneId.of("Asia/Seoul");
            LocalDateTime before = LocalDateTime.now(seoul).truncatedTo(ChronoUnit.SECONDS);

            SuccessResponse<?> success = SuccessResponse.empty();
            ErrorResponse<?> failure = ErrorResponse.from(ErrorResponseCode.UNAUTHORIZED_REQUEST);

            LocalDateTime after = LocalDateTime.now(seoul).truncatedTo(ChronoUnit.SECONDS);
            assertKoreanTimestamp(success.getTimestamp(), before, after);
            assertKoreanTimestamp(failure.getTimestamp(), before, after);

            System.out.println("JVM zone         : " + TimeZone.getDefault().getID());
            System.out.println("JVM now (UTC)    : " + LocalDateTime.now());
            System.out.println("Korean now (KST) : " + LocalDateTime.now(seoul));
            System.out.println("Success timestamp: " + success.getTimestamp());
            System.out.println("Failure timestamp: " + failure.getTimestamp());
        } finally {
            TimeZone.setDefault(original);
        }
    }

    private void assertKoreanTimestamp(String value, LocalDateTime before, LocalDateTime after) {
        LocalDateTime timestamp = LocalDateTime.parse(value,
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        assertFalse(timestamp.isBefore(before), "Response timestamp is earlier than Korean time: " + value);
        assertFalse(timestamp.isAfter(after), "Response timestamp is later than Korean time: " + value);
    }
}
