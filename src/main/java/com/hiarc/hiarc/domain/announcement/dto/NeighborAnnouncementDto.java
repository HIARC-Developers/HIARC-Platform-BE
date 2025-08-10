package com.hiarc.hiarc.domain.announcement.dto;

public record NeighborAnnouncementDto(
        Long announcementId, String title, Long studyId, String studyName, Integer lectureRound) {}
