package com.hiarc.hiarc.domain.announcement.dto.request;

import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;

public record AdminAnnouncementSearchRequest(
        AnnouncementType announcementType, Long semesterId, String title, Boolean isPublic) {}
