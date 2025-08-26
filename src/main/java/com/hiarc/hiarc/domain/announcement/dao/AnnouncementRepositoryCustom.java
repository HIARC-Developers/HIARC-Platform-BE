package com.hiarc.hiarc.domain.announcement.dao;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import com.hiarc.hiarc.domain.announcement.dto.request.AdminAnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AnnouncementRepositoryCustom {
    Page<AnnouncementSimpleResponse> search(AnnouncementSearchRequest request, Pageable pageable);

    Page<AdminAnnouncementSimpleResponse> search(AdminAnnouncementSearchRequest request, Pageable pageable);

    NeighborAnnouncementDto findPrevAnnouncement(AnnouncementSearchRequest request, Announcement base);

    NeighborAnnouncementDto findNextAnnouncement(AnnouncementSearchRequest request, Announcement base);

    NeighborAnnouncementDto findPrevAnnouncement(AdminAnnouncementSearchRequest request, Announcement base);

    NeighborAnnouncementDto findNextAnnouncement(AdminAnnouncementSearchRequest request, Announcement base);

    // 스터디 공지 조회를 위한 메서드 추가
    Page<AnnouncementSimpleResponse> findStudyAnnouncements(Long studyId, Boolean isPublic, Pageable pageable);
}
