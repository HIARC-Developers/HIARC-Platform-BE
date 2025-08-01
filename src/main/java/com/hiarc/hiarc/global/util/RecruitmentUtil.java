package com.hiarc.hiarc.global.util;

import java.time.LocalDateTime;
import org.springframework.stereotype.Component;

@Component
public class RecruitmentUtil {

    public void validateRecruitmentTime(LocalDateTime startDateTime, LocalDateTime endDateTime) {
        if (endDateTime.isBefore(startDateTime)) {
            throw new RuntimeException("종료 시각은 시작 시각보다 이후여야 합니다.");
        }
        if (endDateTime.isBefore(LocalDateTime.now())) {
            throw new RuntimeException("종료 시각은 현재 이후여야 합니다.");
        }
    }
}
