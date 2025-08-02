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
        Boolean isPublic) {

    public static AdminAnnouncementSimpleResponse of(Announcement announcement) {
        return new AdminAnnouncementSimpleResponse(
                announcement.getId(),
                announcement.getAnnouncementType(),
                announcement.getTitle(),
                announcement.getCreatedBy().getId(),
                announcement.getCreatedBy().getName(),
                announcement.getCreatedAt(),
                announcement.getIsPublic());
    }
}
