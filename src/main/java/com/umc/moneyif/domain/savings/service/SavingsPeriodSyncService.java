package com.umc.moneyif.domain.savings.service;

import com.umc.moneyif.domain.member.entity.Member;
import com.umc.moneyif.domain.savings.entity.SavingsPeriod;
import com.umc.moneyif.domain.savings.entity.SavingsPlan;
import com.umc.moneyif.domain.savings.repository.SavingsPeriodRepository;
import com.umc.moneyif.domain.savings.repository.SavingsPlanRepository;
import com.umc.moneyif.global.exception.BaseException;
import com.umc.moneyif.global.response.code.ErrorResponseCode;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 기간만 준비한다. 저축 기록 생성·정산·경험치·보상 지급은 수행하지 않는다. */
@Service
@RequiredArgsConstructor
public class SavingsPeriodSyncService {

    private final SavingsPlanRepository planRepository;
    private final SavingsPeriodRepository periodRepository;
    private final SavingsPeriodCalculator periodCalculator;

    /** 호출자는 같은 트랜잭션에서 회원 비관적 잠금을 먼저 획득해야 한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void sync(Member member, LocalDate today) {
        planRepository.findByMember_MemberId(member.getMemberId())
                .ifPresent(plan -> sync(member, plan, today));
    }

    /** 같은 회원 잠금 안에서 이미 조회한 설정을 재사용하여 중복 SELECT를 피한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void sync(Member member, SavingsPlan plan, LocalDate today) {
        if (plan.getMonthlyAmount() <= 0) {
            return;
        }
        SavingsPeriod latest = periodRepository
                .findFirstByMember_MemberIdOrderByPeriodEndDateDescSavingsPeriodIdDesc(member.getMemberId())
                .orElseThrow(() -> new BaseException(ErrorResponseCode.SERVER_ERROR));
        // 첫 기간은 설정 등록 시 생성한다. 이후에는 마지막 기간 다음부터 현재까지 이어 만든다.
        while (latest.getPeriodEndDate().isBefore(today)) {
            var dates = periodCalculator.calculateNextPeriod(latest.getPeriodEndDate(),
                    plan.getSavingDay(), plan.isMonthEnd());
            boolean rest = plan.consumeNextRest();
            latest = periodRepository.save(SavingsPeriod.builder()
                    .member(member)
                    .baseAmount(plan.getMonthlyAmount())
                    .targetAmount(rest ? 0L : plan.getMonthlyAmount())
                    .rest(rest)
                    .periodStartDate(dates.startDate())
                    .periodEndDate(dates.endDate())
                    .build());
        }
    }
}
