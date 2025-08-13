package com.hiarc.hiarc.domain.announcement.dto.request;

import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record AnnouncementCreateUpdateRequest(
        @NotNull String title,
        String place,
        LocalDateTime scheduleStartAt,
        LocalDateTime scheduleEndAt,
        @NotNull String content,
        @NotNull AnnouncementType announcementType,
        String applicationUrl,
        LocalDate applicationStartAt,
        LocalDate applicationEndAt,
        @NotNull Boolean isPublic,
        Long studyId,
        Integer lectureRound,
        @Size(max = 5) List<String> imageKeys,
        @Size(max = 5) List<String> attachmentUrls) {}
