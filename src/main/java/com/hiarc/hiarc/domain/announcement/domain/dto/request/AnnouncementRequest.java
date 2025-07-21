package com.hiarc.hiarc.domain.announcement.domain.dto.request;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
@Builder
public class AnnouncementRequest {
    private final String title;
    private final String description;
    private final AnnouncementType type;
    private final Boolean isPublic;

    public static AnnouncementRequest fromEntity(Announcement entity) {
        return new AnnouncementRequest(
                entity.getTitle(), entity.getDescription(), entity.getAnnouncementType(), entity.getIsPublic());
    }
}
