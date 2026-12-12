package com.hiarc.hiarc.domain.announcement.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.common.Attachment;
import com.hiarc.hiarc.domain.common.Image;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFailure;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AnnouncementService {

    private final MemberUtil memberUtil;
    private final MemberV3Repository memberV3Repository;
    private final StudentRepository studentRepository;
    private final AnnouncementRepository announcementRepository;
    private final AttachmentRepository attachmentRepository;
    private final ImageRepository imageRepository;
    private final S3Service s3Service;

    @Transactional(readOnly = true)
    public Page<AnnouncementSimpleResponse> searchAnnouncements(AnnouncementSearchRequest request, Pageable pageable) {
        return announcementRepository.search(request, pageable);
    }

    @Transactional(readOnly = true)
    public AnnouncementDetailResponse getAnnouncement(AnnouncementSearchRequest request, Long announcementId) {
        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        MemberV3 currentMember = memberUtil.getCurrentMember().orElse(null);

        // 공개 공지인 경우
        if (announcement.getIsPublic()) {
            validatePublicAnnouncementAccess(announcement, currentMember);
        } else {
            validatePrivateAnnouncementAccess(announcement, currentMember);
        }

        List<String> attachments = attachmentRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Attachment::getSortOrder))
                .map(Attachment::getUrl)
                .toList();

        List<PresignedUrlResponse> images = imageRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Image::getSortOrder))
                .map(image -> new PresignedUrlResponse(
                        image.getResourceKey(), s3Service.generateDownloadPresignedUrl(image.getResourceKey())))
                .toList();

        NeighborAnnouncementDto prev =
                announcementRepository.findPublicPrevious(announcement.getCreatedAt(), PageRequest.of(0, 1)).stream()
                        .findFirst()
                        .map(NeighborAnnouncementDto::from)
                        .orElse(null);
        NeighborAnnouncementDto next =
                announcementRepository.findPublicNext(announcement.getCreatedAt(), PageRequest.of(0, 1)).stream()
                        .findFirst()
                        .map(NeighborAnnouncementDto::from)
                        .orElse(null);

        return AnnouncementDetailResponse.from(announcement, attachments, images, prev, next);
    }

    @Transactional(readOnly = true)
    protected void validatePublicAnnouncementAccess(Announcement announcement, MemberV3 currentMember) {
        if (announcement.getAnnouncementType() == AnnouncementType.STUDY && announcement.getStudy() != null) {
            Study study = announcement.getStudy();
            if (!study.getIsPublic()) { // 비공개 스터디인 경우
                memberUtil.validateStudyAdmin(currentMember, study);
            }
            if (announcement.getLecture() != null) { // 강의 공지인 경우 admin, instructor, student만 접근 가능
                memberUtil.validateLectureAccess(currentMember, study);
            }
        }
    }

    @Transactional(readOnly = true)
    protected void validatePrivateAnnouncementAccess(Announcement announcement, MemberV3 currentMember) {
        if (currentMember == null) { // 로그인 안한 유저는 인가가 아니라 인증 실패라 401
            throw JwtAuthenticationFailure.unauthorized();
        }
        if (announcement.getAnnouncementType() == AnnouncementType.STUDY
                && announcement.getStudy() != null) { // 스터디 공지인 경우
            Study study = announcement.getStudy();
            memberUtil.validateStudyAdmin(currentMember, study);
        } else { // 스터디 공지가 아닌 경우
            memberUtil.validateAdmin(currentMember);
        }
    }
}
