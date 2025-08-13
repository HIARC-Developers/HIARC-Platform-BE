package com.hiarc.hiarc.domain.study.domain;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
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

    private DateRange recruitmentDateRange;

    // Todo: 운영진 측에서 기간으로 컨트롤하는가? 아니면 토글로 컨트롤하는가?
    private boolean isRecruiting;

    private int maxParticipants;

    private int currentParticipants;

    public StudyRecruitment withRecruiting(boolean newStatus) {
        return new StudyRecruitment(
                this.precaution, this.recruitmentDateRange, newStatus, maxParticipants, currentParticipants);
    }

    public boolean isRecruitingNow() {
        return recruitmentDateRange.contains(LocalDate.now());
    }
}
