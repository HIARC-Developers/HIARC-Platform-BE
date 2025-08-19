package com.hiarc.hiarc.domain.announcement.dto;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;

public record NeighborAnnouncementDto(
        Long announcementId, String title, Long studyId, String studyName, Integer lectureRound) {

    public static NeighborAnnouncementDto from(Announcement announcement) {
        return new NeighborAnnouncementDto(
                announcement.getId(),
                announcement.getTitle(),
                announcement.getStudy() != null ? announcement.getStudy().getId() : null,
                announcement.getStudy() != null ? announcement.getStudy().getName() : null,
                announcement.getLecture() != null ? announcement.getLecture().getRound() : null);
    }
}
