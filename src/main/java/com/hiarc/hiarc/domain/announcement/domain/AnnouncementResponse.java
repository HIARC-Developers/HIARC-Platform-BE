package com.hiarc.hiarc.domain.announcement.domain;

import lombok.Builder;
import lombok.Getter;

@Builder
@Getter
public class AnnouncementResponse {
    final Long id;
    final String title;
    final String description;
}
