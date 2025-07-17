package com.hiarc.hiarc.domain.common.vo;

import com.hiarc.hiarc.domain.common.vo.time.DateTimeRange;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Recruitment {

    private String description;

    private DateTimeRange dateTimeRange;
}
