package com.hiarc.hiarc.domain.schedule.dto;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import java.time.LocalDateTime;

public record StudyScheduleDto(
        Long announcementId,
        String studyName,
        String scheduleName,
        boolean isApplicationSchedule,
        LocalDateTime scheduledAt) {

    public static StudyScheduleDto from(Announcement announcement) {
        boolean isApplicationSchedule = announcement.getApplicationForm() != null;
        LocalDateTime scheduledAt = isApplicationSchedule ? null : announcement.getScheduleStartAt();
        return new StudyScheduleDto(
                announcement.getId(),
                announcement.getStudy().getName(),
                announcement.getTitle(),
                isApplicationSchedule,
                scheduledAt);
    }
}
