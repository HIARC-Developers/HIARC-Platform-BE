package com.hiarc.hiarc.domain.study.dto.request;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.common.vo.time.TimeRange;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import java.time.DayOfWeek;

public record CreateStudyRequest(
        String name,
        String introduction,
        Integer totalRound,
        DateRange dateRange,
        TimeRange timeRange,
        DayOfWeek dayOfWeek,
        StudyRecruitment recruitment,
        Long semesterId) {}
