package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.member.repository.MemberRepository;
import com.umc.moneyif.domain.reward.repository.RewardGrantRepository;
import com.umc.moneyif.domain.savings.dto.SavingsRecordPreviewResponse;
import com.umc.moneyif.domain.savings.dto.SavingsRecordRequest;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.exception.SavingsErrorCode;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.domain.savings.repository.SavingsRecordRepository;
import com.umc.moneyif.domain.savings.repository.SavingsSettlementRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SavingsRecordService {

    private final MemberRepository memberRepository;
    private final SavingsPlanRepository planRepository;
    private final SavingsPeriodRepository periodRepository;
    private final SavingsRecordRepository recordRepository;
    private final SavingsSettlementRepository settlementRepository;
    private final RewardGrantRepository rewardGrantRepository;
    private final SavingsRecordCalculator calculator;
    private final Clock clock;

    /** 입력 날짜의 기간과 예상 결과만 조회하며 기록, 도토리, 모아 경험치·상태를 변경하지 않는다. */
    @Transactional(readOnly = true)
    public SavingsRecordPreviewResponse preview(Long memberId, SavingsRecordRequest request) {
        if (memberId == null || memberRepository.findByMemberId(memberId).isEmpty()) {
            throw new BaseException(ErrorResponseCode.UNAUTHORIZED_REQUEST);
        }
        // 컨트롤러의 @Valid를 거치지 않는 직접 서비스 호출에서도 기본 입력을 검증한다.
        if (request == null || request.amount() == null || request.amount() < 1
                || request.savedOn() == null) {
            throw new BaseException(ErrorResponseCode.INVALID_HTTP_MESSAGE_BODY);
        }
        // 서버의 기본 시간대와 관계없이 주입된 한국 시간 Clock으로 오늘을 판단한다.
        if (request.savedOn().isAfter(LocalDate.now(clock))) {
            throw new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR);
        }
        if (!planRepository.existsByMember_MemberId(memberId)) {
            throw new BaseException(SavingsErrorCode.PLAN_NOT_FOUND);
        }
        // 가입일이 아닌 실제 저축일이 포함된 기간을 찾는다. 양 끝 날짜도 허용한다.
        SavingsPeriod period = periodRepository.findByMemberAndSavedOn(memberId, request.savedOn())
                .orElseThrow(() -> new BaseException(ErrorResponseCode.BAD_REQUEST_ERROR));
        Long periodId = period.getSavingsPeriodId();
        // 정산 완료 여부를 먼저 확인해 기록이 잠긴 기간의 미리보기를 차단한다.
        if (settlementRepository.existsBySavingsPeriod_SavingsPeriodId(periodId)) {
            throw new BaseException(SavingsErrorCode.PERIOD_ALREADY_SETTLED);
        }

        long savedBefore = recordRepository.sumAmountByPeriodId(periodId);
        // 현재 합계뿐 아니라 기존 지급 이력도 반영한다. 실제 등록 시에는 다시 조회·계산해야 한다.
        Set<Integer> grantedMilestones = rewardGrantRepository.findGrantedMilestones(periodId);
        SavingsRecordCalculator.Calculation calculation = calculator.calculate(
                period, savedBefore, request.amount(), grantedMilestones);
        return new SavingsRecordPreviewResponse(periodId,
                period.getPeriodStartDate(), period.getPeriodEndDate(), period.getTargetAmount(),
                savedBefore, calculation.savedAmountAfter(), calculation.achievementRateBefore(),
                calculation.achievementRateAfter(), calculation.expectedRewardAcorn(),
                calculation.amountToNextReward());
    }
}
