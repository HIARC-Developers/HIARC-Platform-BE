package com.hiarc.hiarc.domain.member.dto;

import com.hiarc.hiarc.domain.semester.domain.SemesterType;

public record SemesterInfoDto(Long semesterId, Integer semesterYear, SemesterType semesterType) {}
