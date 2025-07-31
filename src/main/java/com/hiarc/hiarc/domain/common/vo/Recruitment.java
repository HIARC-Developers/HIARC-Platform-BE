package com.hiarc.hiarc.domain.common.vo;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import jakarta.persistence.Embeddable;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@AllArgsConstructor
@NoArgsConstructor
public class Recruitment {

    private String description;

    private DateTimeRange dateTimeRange;

    // Todo: 운영진 측에서 기간으로 컨트롤하는가? 아니면 토글로 컨트롤하는가?
    private boolean isRecruiting;

    public Recruitment withRecruiting(boolean newStatus) {
        return new Recruitment(this.description, this.dateTimeRange, newStatus);
    }

    public boolean isRecruitingNow() {
        return dateTimeRange.isInRange(LocalDateTime.now());
    }
}
