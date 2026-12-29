package com.umc.moneyif.domain.guide.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class GuideProgressTest {

    private final LocalDateTime completedAt = LocalDateTime.of(2026, 12, 30, 12, 0);

    @Test
    void completingOnlyFirstSavingDoesNotCompleteWholeGuide() {
        GuideProgress progress = GuideProgress.builder().build();

        progress.completeFirstSaving(completedAt);

        assertEquals(completedAt, progress.getFirstSavingCompletedAt());
        assertNull(progress.getFirstConsultationCompletedAt());
        assertFalse(progress.isCompleted());
    }

    @Test
    void completesWholeGuideWhenConsultationWasAlreadyCompleted() {
        LocalDateTime consultationAt = completedAt.minusHours(1);
        GuideProgress progress = GuideProgress.builder()
                .firstConsultationCompletedAt(consultationAt)
                .build();
        assertFalse(progress.isCompleted());

        progress.completeFirstSaving(completedAt);

        assertTrue(progress.isCompleted());
        assertEquals(consultationAt, progress.getFirstConsultationCompletedAt());
    }

    @Test
    void repeatedSavingPreservesOriginalCompletionTime() {
        GuideProgress progress = GuideProgress.builder().build();

        progress.completeFirstSaving(completedAt);
        progress.completeFirstSaving(completedAt.plusDays(1));

        assertEquals(completedAt, progress.getFirstSavingCompletedAt());
    }

    @Test
    void rejectsMissingCompletionTimeWithoutChangingProgress() {
        GuideProgress progress = GuideProgress.builder().build();

        BaseException exception = assertThrows(BaseException.class,
                () -> progress.completeFirstSaving(null));

        assertEquals(ErrorResponseCode.BAD_REQUEST_ERROR, exception.getBaseResponseCode());
        assertNull(progress.getFirstSavingCompletedAt());
        assertFalse(progress.isCompleted());
    }
}
