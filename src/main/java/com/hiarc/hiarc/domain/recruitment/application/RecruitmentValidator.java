package com.hiarc.hiarc.domain.recruitment.application;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
public class RecruitmentValidator {

    public void validateRecruitmentTime(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new GeneralException(ErrorStatus.INVALID_TIME_RANGE);
        }
        if (endDate.isBefore(LocalDate.now())) {
            throw new GeneralException(ErrorStatus.INVALID_END_TIME);
        }
    }
}
