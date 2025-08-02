package com.hiarc.hiarc.domain.announcement.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.LocalDateTime;

public record AnnouncementSimpleResponse(
        Long announcementId, AnnouncementType announcementType, String title, LocalDateTime createdAt) {

    public static AnnouncementSimpleResponse of(Announcement announcement) {
        return new AnnouncementSimpleResponse(
                announcement.getId(),
                announcement.getAnnouncementType(),
                announcement.getTitle(),
                announcement.getCreatedAt());
    }
}
