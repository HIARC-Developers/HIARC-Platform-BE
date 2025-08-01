package com.hiarc.hiarc.domain.announcement.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAnnounceService {

    private final AnnouncementRepository announcementRepository;
    private final MemberRepository memberRepository;
    private final MemberUtil memberUtil;

    @Transactional
    public AnnouncementDetailResponse createAnnouncement(AnnouncementRequest request) {
        Long currentMemberId = memberUtil.getCurrentMemberId();
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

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
                .author(author)
                .build();
        return AnnouncementDetailResponse.fromEntity(announcementRepository.save(announcement));
    }

    @Transactional
    public AnnouncementDetailResponse updateAnnouncement(Long id, AnnouncementUpdateRequest request) {
        Announcement existingAnnouncement = announcementRepository
                .findById(id)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
        existingAnnouncement.update(request.title(), request.description(), request.type(), request.isPublic());
        return AnnouncementDetailResponse.fromEntity(existingAnnouncement);
    }

    @Transactional
    public void deleteAnnouncement(Long id) throws NotFoundException {
        if (!announcementRepository.existsById(id)) {
            throw new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }
        announcementRepository.deleteById(id);
    }
}
