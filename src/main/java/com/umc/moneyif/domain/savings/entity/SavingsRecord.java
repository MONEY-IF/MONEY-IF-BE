package com.umc.moneyif.domain.savings.entity;

import com.umc.moneyif.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Getter
@Entity
@Table(name = "savings_record")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SavingsRecord extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "savings_record_id")
    private Long savingsRecordId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "savings_period_id", nullable = false)
    private SavingsPeriod savingsPeriod;

    @Column(name = "amount", nullable = false)
    private Long amount;

    // 기록을 입력한 시각(createdAt)과 구분되는 실제 저축 날짜다.
    @Column(name = "saved_on", nullable = false)
    private LocalDate savedOn;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "source_type", nullable = false, length = 20)
    private SavingsRecordSourceType sourceType;

    @Builder
    public SavingsRecord(SavingsPeriod savingsPeriod, Long amount,
            LocalDate savedOn, SavingsRecordSourceType sourceType) {
        this.savingsPeriod = savingsPeriod;
        this.amount = amount;
        this.savedOn = savedOn;
        this.sourceType = sourceType;
    }
}
