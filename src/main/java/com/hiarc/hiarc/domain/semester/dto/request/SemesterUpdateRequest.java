package com.hiarc.hiarc.domain.semester.dto.request;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;
import lombok.Getter;

@Getter
public class SemesterUpdateRequest {
    private Integer year;
    private SemesterType semesterType;
    private LocalDate startDate;
    private LocalDate endDate;
    private ActiveStatus semesterStatus;
}
