package com.hiarc.hiarc.domain.common.vo;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import jakarta.persistence.Embeddable;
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
    private boolean isRecruiting;

    public Recruitment withRecruiting(boolean newStatus) {
        return new Recruitment(this.description, this.dateTimeRange, newStatus);
    }
}
