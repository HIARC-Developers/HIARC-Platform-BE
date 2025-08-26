package com.hiarc.hiarc.domain.announcement.dto.request;

import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;

public record AnnouncementRequest(String title, String description, AnnouncementType type, Boolean isPublic) {}
