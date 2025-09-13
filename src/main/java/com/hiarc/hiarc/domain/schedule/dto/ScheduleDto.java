package com.hiarc.hiarc.domain.schedule.dto;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import java.time.LocalDateTime;

public record ScheduleDto(
        Long announcementId,
        AnnouncementType announcementType,
        Long studyId,
        String studyName,
        Integer lectureRound,
        String scheduleName,
        Boolean isScheduled,
        LocalDateTime scheduledAt,
        LocalDateTime createdAt) {

    public static ScheduleDto from(Announcement announcement) {
        return new ScheduleDto(
                announcement.getId(),
                announcement.getAnnouncementType(),
                announcement.getStudy() != null ? announcement.getStudy().getId() : null,
                announcement.getStudy() != null ? announcement.getStudy().getName() : null,
                announcement.getLecture() != null ? announcement.getLecture().getRound() : null,
                announcement.getTitle(),
                announcement.getScheduleStartAt() != null,
                announcement.getScheduleStartAt(),
                announcement.getCreatedAt());
    }

    public static ScheduleDto fromSeason(Season season) {
        return new ScheduleDto(
                null, AnnouncementType.RATING, null, null, null, season.getDescription(), null, null, null);
    }

    public static ScheduleDto fromEvent(Event event) {
        return new ScheduleDto(
                null, AnnouncementType.RATING, null, null, null, event.getDescription(), null, null, null);
    }
}
