package com.hiarc.hiarc.domain.award.dto.request;

import com.hiarc.hiarc.domain.semester.domain.SemesterType;

public record AwardSearchRequest(
        String organization,
        String awardName,
        String memberName,
        String bojHandle,
        Boolean isOfficial,
        Integer semesterYear,
        SemesterType semesterType) {}
