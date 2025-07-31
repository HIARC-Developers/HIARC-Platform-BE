package com.hiarc.hiarc.domain.announcement.domain.application;

import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.domain.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.domain.dto.response.AnnouncementListResponse;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import com.hiarc.hiarc.global.security.UserPrincipal;
import jakarta.persistence.criteria.Predicate;
import jakarta.transaction.Transactional;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestParam;

@Service
@Transactional
public class AnnouncementService {
    @Autowired
    private AnnouncementRepository announcementRepository;

    @Autowired
    private MemberRepository memberRepository;

    public Page<AnnouncementListResponse> searchAnnouncements(
            @PageableDefault(page = 0, size = 10) Pageable pageable,
            @RequestParam(required = false) AnnouncementType type,
            @RequestParam(required = false) String query) {
        Specification<Announcement> spec = (root, cq, cb) -> {
            Predicate p = cb.conjunction();
            if (type != null) {
                p = cb.and(p, cb.equal(root.get("announcementType"), type));
            }
            if (query != null && !query.trim().isEmpty()) {
                p = cb.and(p, cb.like(root.get("title"), "%" + query + "%"));
            }
            return p;
        };
        return announcementRepository.findAll(spec, pageable).map(AnnouncementListResponse::fromEntity);
    }

    public AnnouncementDetailResponse updateAnnouncement(Long id, AnnouncementUpdateRequest request) {
        Announcement existingAnnouncement = announcementRepository
                .findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
        existingAnnouncement.update(
                request.getTitle(), request.getDescription(), request.getType(), request.getIsPublic());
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
        UserPrincipal userPrincipal = (UserPrincipal)
                SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        Member author = memberRepository
                .findById(userPrincipal.getMemberId())
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

        if (request.getTitle() == null) {
            throw new IllegalArgumentException("제목은 필수 입력 항목입니다");
        }
        if (request.getDescription() == null) {
            throw new IllegalArgumentException("내용은 필수 입력 항목입니다");
        }
        Announcement announcement = Announcement.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .announcementType(request.getType())
                .author(author)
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
