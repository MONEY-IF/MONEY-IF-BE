package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.guide.entity.GuideProgress;
import com.umc.moneyif.domain.guide.repository.GuideProgressRepository;
import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.moa.entity.Moa;
import com.umc.moneyif.domain.moa.repository.MoaRepository;
import com.umc.moneyif.domain.reward.entity.AcornTransaction;
import com.umc.moneyif.domain.reward.entity.AcornTransactionType;
import com.umc.moneyif.domain.reward.entity.RewardGrant;
import com.umc.moneyif.domain.reward.entity.RewardType;
import com.umc.moneyif.domain.reward.repository.AcornTransactionRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.dto.SavingsRecordCreateResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordCancelResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordPreviewResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.entity.SavingsRecord;
import com.umc.moneyif.domain.savings.entity.SavingsRecordSourceType;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.repository.SavingsSettlementRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SavingsRecordService {

    private static final int GUIDE_REWARD_ACORN = 20;

    private final MemberRepository memberRepository;
    private final SavingsPlanRepository planRepository;
    private final SavingsPeriodRepository periodRepository;
    private final SavingsRecordRepository recordRepository;
    private final SavingsSettlementRepository settlementRepository;
    private final RewardGrantRepository rewardGrantRepository;
    private final MoaRepository moaRepository;
    private final GuideProgressRepository guideProgressRepository;
    private final AcornTransactionRepository acornTransactionRepository;
    private final SavingsRecordCalculator calculator;
    private final Clock clock;
    private final SavingsPeriodSyncService periodSyncService;

    /** 필요한 기간은 준비하지만 기록·도토리·가이드 완료·모아 경험치와 상태는 변경하지 않는다. */
    @Transactional
    public SavingsRecordPreviewResponse preview(Long memberId, SavingsRecordRequest request) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        Member member = memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));
        SavingsPeriod period = prepareRecordablePeriod(member, request);
        Long periodId = period.getSavingsPeriodId();
        long savedBefore = recordRepository.sumAmountByPeriodId(periodId);
        Set<Integer> grantedMilestones = rewardGrantRepository.findGrantedMilestones(periodId);
        SavingsRecordCalculator.Calculation calculation = calculator.calculate(
                period, savedBefore, request.amount(), grantedMilestones);
        return new SavingsRecordPreviewResponse(periodId,
                period.getPeriodStartDate(), period.getPeriodEndDate(), period.getTargetAmount(),
                savedBefore, calculation.savedAmountAfter(), calculation.achievementRateBefore(),
                calculation.achievementRateAfter(), calculation.expectedRewardAcorn(),
                calculation.amountToNextReward());
    }

    @Transactional
    public SavingsRecordCreateResponse create(Long memberId, SavingsRecordRequest request) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        // 잔액·가이드를 수정하는 다른 기능도 같은 회원 잠금을 사용해야 한다.
        Member member = memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));
        SavingsPeriod period = prepareRecordablePeriod(member, request);
        Moa moa = moaRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.SERVER_ERROR));
        GuideProgress guide = guideProgressRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.SERVER_ERROR));

        Long periodId = period.getSavingsPeriodId();
        long savedBefore = recordRepository.sumAmountByPeriodId(periodId);
        Set<Integer> grantedMilestones = rewardGrantRepository.findGrantedMilestones(periodId);
        SavingsRecordCalculator.Calculation calculation = calculator.calculate(
                period, savedBefore, request.amount(), grantedMilestones);
        SavingsRecord record = recordRepository.save(SavingsRecord.builder()
                .savingsPeriod(period)
                .amount(request.amount())
                .savedOn(request.savedOn())
                .sourceType(SavingsRecordSourceType.MANUAL)
                .build());

        LocalDateTime now = LocalDateTime.now(clock);
        for (SavingsRecordCalculator.MilestoneReward reward : calculation.milestoneRewards()) {
            payReward(RewardGrant.builder()
                    .member(member)
                    .rewardType(RewardType.SAVINGS_MILESTONE)
                    .savingsPeriod(period)
                    .milestonePercent(reward.milestonePercent())
                    .acornAmount((long) reward.acornAmount())
                    .grantedAt(now)
                    .build(), moa);
        }

        guide.completeFirstSaving(now);
        int guideRewardAcorn = 0;
        if (guide.isCompleted() && !rewardGrantRepository.existsByMember_MemberIdAndRewardType(
                memberId, RewardType.GUIDE_COMPLETION)) {
            guideRewardAcorn = GUIDE_REWARD_ACORN;
            payReward(RewardGrant.builder()
                    .member(member)
                    .rewardType(RewardType.GUIDE_COMPLETION)
                    .acornAmount((long) guideRewardAcorn)
                    .grantedAt(now)
                    .build(), moa);
        }

        return new SavingsRecordCreateResponse(record.getSavingsRecordId(), periodId,
                record.getAmount(), record.getSavedOn(), calculation.savedAmountAfter(),
                calculation.achievementRateAfter(), calculation.expectedRewardAcorn(),
                guideRewardAcorn, moa.getAcornBalance(), guide.isCompleted());
    }

    @Transactional
    public SavingsRecordCancelResponse cancel(Long memberId, Long recordId) {
        if (memberId == null) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        if (recordId == null || recordId < 1) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        memberRepository.findByMemberIdForUpdate(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST));
        SavingsRecord record = recordRepository.findById(recordId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR));
        SavingsPeriod period = record.getSavingsPeriod();
        if (!memberId.equals(period.getMember().getMemberId())) {
            throw new BaseException(ErrorResponseCode.ACCESS_DENIED_REQUEST);
        }
        Long periodId = period.getSavingsPeriodId();
        if (settlementRepository.existsBySavingsPeriod_SavingsPeriodId(periodId)) {
            throw new BaseException(SavingsErrorCode.PERIOD_ALREADY_SETTLED);
        }
        SavingsRecord latest = recordRepository
                .findFirstBySavingsPeriod_Member_MemberIdOrderByCreatedAtDescSavingsRecordIdDesc(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR));
        if (!recordId.equals(latest.getSavingsRecordId())) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        Moa moa = moaRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BaseException(ErrorResponseCode.SERVER_ERROR));

        // 보상·가이드 이력은 유지하고, 삭제가 반영된 합계만 다시 조회한다.
        recordRepository.delete(record);
        recordRepository.flush();
        long savedAmount = recordRepository.sumAmountByPeriodId(periodId);
        return new SavingsRecordCancelResponse(recordId, periodId, savedAmount,
                calculator.achievementRate(period, savedAmount), moa.getAcornBalance());
    }

    private void payReward(RewardGrant reward, Moa moa) {
        moa.addAcorns(reward.getAcornAmount());
        RewardGrant savedReward = rewardGrantRepository.save(reward);
        acornTransactionRepository.save(AcornTransaction.builder()
                .member(reward.getMember())
                .transactionType(AcornTransactionType.REWARD)
                .rewardGrant(savedReward)
                .amount(reward.getAcornAmount())
                .balanceAfter(moa.getAcornBalance())
                .build());
    }

    private SavingsPeriod prepareRecordablePeriod(Member member, SavingsRecordRequest request) {
        Long memberId = member.getMemberId();
        // 컨트롤러의 @Valid를 거치지 않는 직접 서비스 호출에서도 기본 입력을 검증한다.
        if (request == null || request.amount() == null || request.amount() < 1
                || request.savedOn() == null) {
            throw new BaseException(ErrorResponseCode.INVALID_HTTP_MESSAGE_BODY);
        }
        // 서버의 기본 시간대와 관계없이 주입된 한국 시간 Clock으로 오늘을 판단한다.
        LocalDate today = LocalDate.now(clock);
        if (request.savedOn().isAfter(today)) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        SavingsPlan plan = planRepository.findByMember_MemberId(memberId)
                .orElseThrow(() -> new BaseException(SavingsErrorCode.PLAN_NOT_FOUND));
        // 정산 준비 요청을 거치지 않아도 기록에 필요한 기간을 먼저 확보한다.
        // 위의 입력·설정 검증을 통과한 경우에만 기간 생성과 쉬기 예약 소비를 진행한다.
        periodSyncService.sync(member, plan, today);
        // 가입일이 아닌 실제 저축일이 포함된 기간을 찾는다. 양 끝 날짜도 허용한다.
        SavingsPeriod period = periodRepository.findByMemberAndSavedOn(memberId, request.savedOn())
                .orElseThrow(() -> new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR));
        if (settlementRepository.existsBySavingsPeriod_SavingsPeriodId(period.getSavingsPeriodId())) {
            throw new BaseException(SavingsErrorCode.PERIOD_ALREADY_SETTLED);
        }
        return period;
    }
}
