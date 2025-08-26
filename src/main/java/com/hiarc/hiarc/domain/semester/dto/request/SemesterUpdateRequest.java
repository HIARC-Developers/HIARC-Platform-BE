package com.hiarc.hiarc.domain.semester.dto.request;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;

public record SemesterUpdateRequest(
        Integer year, SemesterType semesterType, LocalDate startDate, LocalDate endDate, ActiveStatus semesterStatus) {}
