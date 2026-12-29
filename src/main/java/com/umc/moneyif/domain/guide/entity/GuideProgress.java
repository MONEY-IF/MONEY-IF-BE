package com.umc.moneyif.domain.guide.entity;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.global.entity.BaseEntity;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "guide_progress")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GuideProgress extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "guide_progress_id")
    private Long guideProgressId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    @Column(name = "first_saving_completed_at")
    private LocalDateTime firstSavingCompletedAt;

    @Column(name = "first_consultation_completed_at")
    private LocalDateTime firstConsultationCompletedAt;

    @Builder
    public GuideProgress(Member member, LocalDateTime firstSavingCompletedAt,
            LocalDateTime firstConsultationCompletedAt) {
        this.member = member;
        this.firstSavingCompletedAt = firstSavingCompletedAt;
        this.firstConsultationCompletedAt = firstConsultationCompletedAt;
    }

    /** 최초 저축 기록 등록 시각만 남긴다. 이후 등록에서는 기존 완료 시각을 유지한다. */
    public void completeFirstSaving(LocalDateTime completedAt) {
        if (completedAt == null) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        if (this.firstSavingCompletedAt == null) {
            this.firstSavingCompletedAt = completedAt;
        }
    }

    // 첫 저축과 첫 소비 상담을 모두 완료해야 시작 가이드 전체 완료다.
    public boolean isCompleted() {
        return firstSavingCompletedAt != null && firstConsultationCompletedAt != null;
    }
}

