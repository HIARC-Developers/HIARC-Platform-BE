package com.hiarc.hiarc.domain.announcement.domain.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.format.DateTimeFormatter;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class AnnouncementListResponse {
    private final Long id;
    private final AnnouncementType announcementType;
    private final String title;
    private final String author;
    private final String createdAt;

    public static AnnouncementListResponse fromEntity(Announcement entity) {
        String authorName = (entity.getAuthor() != null) ? entity.getAuthor().getBojHandle() : "N/A";
        return new AnnouncementListResponse(
                entity.getId(),
                entity.getAnnouncementType(),
                entity.getTitle(),
                authorName,
                entity.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
    }
}
