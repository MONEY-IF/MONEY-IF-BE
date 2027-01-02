package com.umc.moneyif.domain.member.validation;

import com.umc.moneyif.domain.member.dto.AgreementRequest;
import com.umc.moneyif.domain.member.entity.TermsType;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public class CompleteAgreementsValidator
        implements ConstraintValidator<CompleteAgreements, List<AgreementRequest>> {

    @Override
    public boolean isValid(List<AgreementRequest> agreements, ConstraintValidatorContext context) {
        if (agreements == null || agreements.contains(null)) {
            return false;
        }
        // 약관 종류가 빈 항목은 그 항목의 @NotNull이 알린다. 같은 실수로 문구가 둘 나가지 않게 넘긴다.
        if (agreements.stream().map(AgreementRequest::termsType).anyMatch(Objects::isNull)) {
            return true;
        }
        Set<TermsType> types = EnumSet.noneOf(TermsType.class);
        agreements.forEach(a -> types.add(a.termsType()));
        return agreements.size() == TermsType.values().length
                && types.size() == TermsType.values().length;
    }
}
