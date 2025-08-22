package com.hiarc.hiarc.domain.auth.dto;

import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;

public record ApprovedNotificationDto(
        Long semesterId, Integer semesterYear, SemesterType semesterType, String greetingDescription) {

    public static ApprovedNotificationDto from(Semester semester) {
        return new ApprovedNotificationDto(
                semester.getId(),
                semester.getSemesterYear(),
                semester.getSemesterType(),
                semester.getRecruitment() != null ? semester.getRecruitment().getGreetingDescription() : null);
    }
}
