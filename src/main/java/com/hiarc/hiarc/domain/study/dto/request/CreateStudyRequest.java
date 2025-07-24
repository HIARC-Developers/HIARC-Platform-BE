package com.hiarc.hiarc.domain.study.dto.request;

import com.hiarc.hiarc.domain.common.vo.Recruitment;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.common.vo.time.TimeRange;
import java.time.DayOfWeek;
import lombok.Getter;

@Getter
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
