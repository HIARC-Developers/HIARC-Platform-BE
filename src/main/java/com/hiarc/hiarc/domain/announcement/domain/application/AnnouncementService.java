package com.hiarc.hiarc.domain.announcement.domain.application;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.domain.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementListResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import jakarta.transaction.Transactional;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestParam;

// Todo: Admin Service 클래스 분리
@Service
@Transactional
@RequiredArgsConstructor
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;

    public Page<AnnouncementListResponse> searchAnnouncements(
            @PageableDefault(page = 0, size = 10) Pageable pageable,
            @RequestParam(required = false) AnnouncementType type,
            @RequestParam(required = false) String query) {
        return null;
    }

    public AnnouncementDetailResponse updateAnnouncement(Long id, AnnouncementUpdateRequest request) {
        Announcement existingAnnouncement = announcementRepository
                .findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
        existingAnnouncement.update(request.title(), request.description(), request.type(), request.isPublic());
        return AnnouncementDetailResponse.fromEntity(existingAnnouncement);
    }

    public List<AnnouncementDetailResponse> getAllAnnouncements() {
        List<Announcement> announcements = announcementRepository.findAll();
        return announcements.stream()
                .map(AnnouncementDetailResponse::fromEntity)
                .toList();
    }

    public AnnouncementDetailResponse getAnnouncement(Long id) throws NotFoundException {
        Announcement announcement = announcementRepository
                .findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
        return AnnouncementDetailResponse.fromEntity(announcement);
    }

    public AnnouncementDetailResponse createAnnouncement(AnnouncementRequest request) {
        if (request.title() == null) {
            throw new IllegalArgumentException("제목은 필수 입력 항목입니다");
        }
        if (request.description() == null) {
            throw new IllegalArgumentException("내용은 필수 입력 항목입니다");
        }
        Announcement announcement = Announcement.builder()
                .title(request.title())
                .description(request.description())
                .announcementType(request.type())
                .build();
        return AnnouncementDetailResponse.fromEntity(announcementRepository.save(announcement));
    }

    public void deleteAnnouncement(Long id) throws NotFoundException {
        if (!announcementRepository.existsById(id)) {
            throw new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }
        announcementRepository.deleteById(id);
    }
}
