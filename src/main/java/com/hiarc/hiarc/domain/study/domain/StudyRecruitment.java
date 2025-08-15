package com.hiarc.hiarc.domain.study.domain;

import jakarta.persistence.Embeddable;
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class StudyRecruitment {

    private String precaution;

    private LocalDate startDate;

    private LocalDate endDate;

    // Todo: 삭제 예정
    private int maxParticipants;

    private int currentParticipants;

    public boolean isBeforeRecruiting() {
        return startDate != null && LocalDate.now().isBefore(startDate);
    }

    public boolean isRecruitingNow() {
        if (startDate == null || endDate == null) {
            return false;
        }
        return !LocalDate.now().isBefore(startDate) && !LocalDate.now().isAfter(endDate);
    }

    public boolean isAfterRecruiting() {
        return endDate != null && LocalDate.now().isAfter(endDate);
    }
}
