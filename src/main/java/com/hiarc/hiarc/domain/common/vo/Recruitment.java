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

    public boolean isRecruitingNow() {
        return dateTimeRange.isInRange(LocalDateTime.now());
    }
}
