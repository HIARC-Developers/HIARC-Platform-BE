package com.hiarc.hiarc.domain.semester.dto.request;

import com.hiarc.hiarc.domain.semester.domain.SemesterType;

public record SemesterCreateRequest(Integer semesterYear, SemesterType semesterType) {}
