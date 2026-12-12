package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.domain.MemberDisplay;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.domain.Study;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record StudyDetailResponse(
        Long studyId,
        String name,
        Boolean isGroupStudy,
        Long semesterId,
        ActiveStatus studyStatus,
        String introduction,
        String lang,
        Integer currentParticipants,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate recruitmentStartDate,
        LocalDate recruitmentEndDate,
        String precaution,
        Integer semesterYear,
        SemesterType semesterType,
        List<DayOfWeek> scheduledDays,
        LocalTime startTime,
        Boolean isOnline,
        Long instructorId,
        String instructorName,
        String instructorHandle,
        Boolean isInstructor,
        Boolean isStudent) {

    public static StudyDetailResponse from(Study study, Boolean isInstructor, Boolean isStudent) {

        LocalDate startDate =
                study.getDateRange() != null ? study.getDateRange().getStartDate() : null;
        LocalDate endDate = study.getDateRange() != null ? study.getDateRange().getEndDate() : null;
        LocalDate recruitmentStartDate =
                study.getRecruitment() != null ? study.getRecruitment().getStartDate() : null;

        LocalDate recruitmentEndDate =
                study.getRecruitment() != null ? study.getRecruitment().getEndDate() : null;

        String precaution =
                study.getRecruitment() != null ? study.getRecruitment().getPrecaution() : null;

        MemberDisplay instructor = study.displayInstructor();

        return new StudyDetailResponse(
                study.getId(),
                study.getName(),
                study.isGroupStudy(),
                study.getSemester().getId(),
                study.getStudyStatus(),
                study.getIntroduction(),
                study.getLang(),
                study.getStudents().size(),
                startDate,
                endDate,
                recruitmentStartDate,
                recruitmentEndDate,
                precaution,
                study.getSemester().getSemesterYear(),
                study.getSemester().getSemesterType(),
                study.getScheduledDays(), // 여기
                study.getStartTime(),
                study.getIsOnline(),
                instructor.memberId(),
                instructor.name(),
                instructor.handle(),
                isInstructor,
                isStudent);
    }
}
