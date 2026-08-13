package com.hiarc.hiarc.domain.announcement.dto.response;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.domain.ApplicationForm;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record AdminAnnouncementDetailResponse(
        Long announcementId,
        String title,
        String place,
        LocalDateTime scheduleStartAt,
        LocalDateTime scheduleEndAt,
        String content,
        AnnouncementType announcementType,
        Long authorId,
        String authorName,
        LocalDateTime createdAt,
        String applicationUrl,
        LocalDate applicationStartAt,
        LocalDate applicationEndAt,
        Boolean isPublic,
        Long semesterId,
        List<String> attachmentUrls,
        List<PresignedUrlResponse> imageUrls,
        Long studyId,
        String studyName,
        Integer lectureRound,
        NeighborAnnouncementDto prev,
        NeighborAnnouncementDto next,
        // 기존 필드는 하나도 바꾸지 않고 뒤에 덧붙이기만 한다 — 프론트가 깨지지 않는다.
        LinearSolveSyncStatusResponse linearSolveSync) {

    public static AdminAnnouncementDetailResponse from(
            Announcement announcement,
            List<String> attachmentUrls,
            List<PresignedUrlResponse> imageUrls,
            NeighborAnnouncementDto prev,
            NeighborAnnouncementDto next) {
        ApplicationForm form = announcement.getApplicationForm();
        return new AdminAnnouncementDetailResponse(
                announcement.getId(),
                announcement.getTitle(),
                announcement.getPlace(),
                announcement.getScheduleStartAt(),
                announcement.getScheduleEndAt(),
                announcement.getContent(),
                announcement.getAnnouncementType(),
                announcement.getCreatedBy().getId(),
                announcement.getCreatedBy().getName(),
                announcement.getCreatedAt(),
                form != null ? form.getApplicationUrl() : null,
                (form != null && form.getDateRange() != null)
                        ? form.getDateRange().getStartDate()
                        : null,
                (form != null && form.getDateRange() != null)
                        ? form.getDateRange().getEndDate()
                        : null,
                announcement.getIsPublic(),
                announcement.getSemester().getId(),
                attachmentUrls,
                imageUrls,
                announcement.getStudy() != null ? announcement.getStudy().getId() : null,
                announcement.getStudy() != null ? announcement.getStudy().getName() : null,
                announcement.getLecture() != null ? announcement.getLecture().getRound() : null,
                prev,
                next,
                LinearSolveSyncStatusResponse.from(announcement));
    }
}
