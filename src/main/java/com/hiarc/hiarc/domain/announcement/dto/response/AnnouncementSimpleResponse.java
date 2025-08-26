package com.hiarc.hiarc.domain.announcement.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.LocalDateTime;

public record AnnouncementSimpleResponse(
        Long announcementId,
        AnnouncementType announcementType,
        String title,
        LocalDateTime createdAt,
        Long studyId,
        String studyName,
        Integer lectureRound) {

    public static AnnouncementSimpleResponse from(Announcement announcement) {
        return new AnnouncementSimpleResponse(
                announcement.getId(),
                announcement.getAnnouncementType(),
                announcement.getTitle(),
                announcement.getCreatedAt(),
                announcement.getStudy() != null ? announcement.getStudy().getId() : null,
                announcement.getStudy() != null ? announcement.getStudy().getName() : null,
                announcement.getLecture() != null ? announcement.getLecture().getRound() : null);
    }
}
