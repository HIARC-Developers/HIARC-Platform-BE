package com.hiarc.hiarc.domain.announcement.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.LocalDateTime;

public record AdminAnnouncementSimpleResponse(
        Long announcementId,
        AnnouncementType announcementType,
        String title,
        Long authorId,
        String authorName,
        LocalDateTime createdAt,
        Boolean isPublic,
        Long studyId,
        String studyName,
        Integer lectureRound) {

    public static AdminAnnouncementSimpleResponse from(Announcement announcement) {
        return new AdminAnnouncementSimpleResponse(
                announcement.getId(),
                announcement.getAnnouncementType(),
                announcement.getTitle(),
                announcement.displayAuthor().memberId(),
                announcement.displayAuthor().name(),
                announcement.getCreatedAt(),
                announcement.getIsPublic(),
                announcement.getStudy() != null ? announcement.getStudy().getId() : null,
                announcement.getStudy() != null ? announcement.getStudy().getName() : null,
                announcement.getLecture() != null ? announcement.getLecture().getRound() : null);
    }
}
