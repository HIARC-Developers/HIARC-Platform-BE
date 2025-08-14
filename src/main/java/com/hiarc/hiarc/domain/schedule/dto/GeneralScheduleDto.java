package com.hiarc.hiarc.domain.schedule.dto;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import java.time.LocalDateTime;

public record GeneralScheduleDto(
        Long announcementId, String scheduleName, boolean isApplicationSchedule, LocalDateTime scheduledAt) {

    public static GeneralScheduleDto from(Announcement announcement) {
        boolean isApplicationSchedule = announcement.getApplicationForm() != null;
        LocalDateTime scheduledAt = isApplicationSchedule ? null : announcement.getScheduleStartAt();
        return new GeneralScheduleDto(
                announcement.getId(), announcement.getTitle(), isApplicationSchedule, scheduledAt);
    }
}
