package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.study.domain.vo.WeeklyStatus;

public record CurrentStudyParticipantResponse(String studyName, WeeklyStatus attendance, WeeklyStatus assignment) {}
