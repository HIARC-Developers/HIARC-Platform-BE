package com.hiarc.hiarc.domain.study.dto.request;

import com.hiarc.hiarc.domain.common.vo.Recruitment;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.common.vo.time.TimeRange;
import java.time.DayOfWeek;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateStudyRequest {
    private String name;
    private String introduction;
    private Integer totalRound;
    private DateRange dateRange;
    private TimeRange timeRange;
    private DayOfWeek dayOfWeek;
    private Recruitment recruitment;
    private Long semesterId;
}
