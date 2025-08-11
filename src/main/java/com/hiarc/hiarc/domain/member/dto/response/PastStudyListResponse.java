package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.vo.WeeklyStatus;

public record PastStudyListResponse(
        Semester semester, String studyName, WeeklyStatus attendance, WeeklyStatus assignment) {}
