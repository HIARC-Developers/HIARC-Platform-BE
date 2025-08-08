package com.hiarc.hiarc.global.util;

import java.time.LocalDate;
import org.springframework.stereotype.Component;

@Component
public class RecruitmentUtil {

    public void validateRecruitmentTime(LocalDate startDate, LocalDate endDate) {
        if (endDate.isBefore(startDate)) {
            throw new RuntimeException("종료 시각은 시작 시각보다 이후여야 합니다.");
        }
        if (endDate.isBefore(LocalDate.now())) {
            throw new RuntimeException("종료 시각은 현재 이후여야 합니다.");
        }
    }
}
