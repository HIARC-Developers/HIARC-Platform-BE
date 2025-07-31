package com.hiarc.hiarc.domain.announcement.domain.dto.request;

import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;

public record AnnouncementUpdateRequest(String title, String description, AnnouncementType type, Boolean isPublic) {}
