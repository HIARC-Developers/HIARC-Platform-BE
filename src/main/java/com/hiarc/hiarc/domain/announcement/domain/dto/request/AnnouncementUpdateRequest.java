package com.hiarc.hiarc.domain.announcement.domain.dto.request;

import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AnnouncementUpdateRequest {

    private String title;
    private String description;
    private AnnouncementType type;
    private Boolean isPublic;
}
