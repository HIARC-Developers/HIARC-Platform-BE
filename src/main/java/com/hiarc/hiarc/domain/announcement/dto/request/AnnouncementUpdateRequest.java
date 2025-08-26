package com.hiarc.hiarc.domain.announcement.dto.request;

import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record AnnouncementUpdateRequest(
        String title,
        String place,
        LocalDateTime scheduleStartAt,
        LocalDateTime scheduleEndAt,
        String content,
        AnnouncementType announcementType,
        String applicationUrl,
        LocalDate applicationStartAt,
        LocalDate applicationEndAt,
        Boolean isPublic,
        Long studyId,
        Integer lectureRound,
        @Size(max = 5) List<String> imageKeys,
        @Size(max = 5) List<String> attachmentUrls) {}
