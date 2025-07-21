package com.hiarc.hiarc.domain.announcement.domain.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import java.time.LocalDateTime;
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

    // fromEntity와 같은 변환 메서드 필요
    public static AnnouncementListResponse fromEntity(Announcement entity) {
        return new AnnouncementListResponse(
                entity.getId(),
                entity.getAnnouncementType(),
                entity.getTitle(),
                entity.getAuthor().getBojHandle(),
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
    }
}
