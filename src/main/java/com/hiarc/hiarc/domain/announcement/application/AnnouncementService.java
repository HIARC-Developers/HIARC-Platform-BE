package com.hiarc.hiarc.domain.announcement.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementListResponse;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.web.PageableDefault;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RequestParam;

@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private final AnnouncementRepository announcementRepository;

    // Todo: 비공개 공지사항은 빼야함, SimpleResponse로 변경
    @Transactional(readOnly = true)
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

    /*
        // Todo: 비공개 공지사항은 빼야함.
        @Transactional(readOnly = true)
        public AnnouncementDetailResponse getAnnouncement(Long id) {
            Announcement announcement = announcementRepository
                    .findById(id)
                    .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
            return AnnouncementDetailResponse.of(announcement);
        }
    */
}
