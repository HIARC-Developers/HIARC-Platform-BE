package com.hiarc.hiarc.domain.announcement.domain.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class AnnouncementDetailResponse {
    private final Long id;
    private final String title;
    private final String description;
    private final AnnouncementType type;

    public static AnnouncementDetailResponse fromEntity(Announcement entity) {
        return new AnnouncementDetailResponse(
                entity.getId(), entity.getTitle(), entity.getDescription(), entity.getAnnouncementType());
    }
}
