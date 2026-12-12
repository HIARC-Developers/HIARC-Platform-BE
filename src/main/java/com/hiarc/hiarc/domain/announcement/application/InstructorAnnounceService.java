package com.hiarc.hiarc.domain.announcement.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AdminAnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 스터디 강사의 공지 관리 서비스 (구 InstructorStudyService 공지 위임 4메서드 — M5-1에서 announcement 모듈로 이관, URL 불변).
 *
 * <p>스터디 권한 검사는 study 모듈의 StudyPermissionEvaluator·MemberUtil을 참조한다(announcement→study 허용 방향).
 */
@Service
@RequiredArgsConstructor
public class InstructorAnnounceService {

    private final MemberUtil memberUtil;
    private final MemberV3Repository memberV3Repository;
    private final StudyRepository studyRepository;
    private final AnnouncementRepository announcementRepository;
    private final AdminAnnounceService adminAnnounceService;

    @Transactional
    public PresignedUrlResponse generatePresignedUrl(Long studyId, String contentType) {
        // 스터디 강사 권한 검증
        Long currentMemberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 author = memberV3Repository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        memberUtil.validateStudyAdmin(author, study);

        return adminAnnounceService.getPresignedUrl(contentType);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AdminAnnouncementSimpleResponse createAnnouncement(Long studyId, AnnouncementCreateRequest request) {
        // 스터디 강사 권한 검증
        validateStudyAdminOrInstructor(studyId);

        // announcementType이 Study인 경우만 허용 — 요청 값 검증이라 400
        if (request.announcementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_TYPE_NOT_STUDY);
        }

        // Todo: studyId를 프론트에서 두번 받는 문제가 있음.
        // request에 studyId 설정
        AnnouncementCreateRequest requestWithStudyId = new AnnouncementCreateRequest(
                request.title(),
                request.place(),
                request.scheduleStartAt(),
                request.scheduleEndAt(),
                request.content(),
                request.announcementType(),
                request.applicationUrl(),
                request.applicationStartAt(),
                request.applicationEndAt(),
                request.isPublic(),
                studyId, // studyId 설정
                request.lectureRound(),
                request.imageKeys(),
                request.attachmentUrls());

        return adminAnnounceService.createAnnouncement(requestWithStudyId);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public AdminAnnouncementSimpleResponse updateAnnouncement(
            Long studyId, Long announcementId, AnnouncementUpdateRequest request) {
        // 스터디 강사 권한 검증
        validateStudyAdminOrInstructor(studyId);

        // announcementType이 Study인 경우만 허용 — 요청 값 검증이라 400
        if (request.announcementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_TYPE_NOT_STUDY);
        }

        // Todo: studyId를 프론트에서 두번 받는 문제가 있음.
        // request에 studyId 설정
        AnnouncementUpdateRequest requestWithStudyId = new AnnouncementUpdateRequest(
                request.title(),
                request.place(),
                request.scheduleStartAt(),
                request.scheduleEndAt(),
                request.content(),
                request.announcementType(),
                request.applicationUrl(),
                request.applicationStartAt(),
                request.applicationEndAt(),
                request.isPublic(),
                studyId, // studyId 설정
                request.lectureRound(),
                request.imageKeys(),
                request.attachmentUrls());

        return adminAnnounceService.updateAnnouncement(announcementId, requestWithStudyId);
    }

    @PreAuthorize("@studyPermissionEvaluator.isInstructor(#studyId)")
    @Transactional
    public void deleteAnnouncement(Long studyId, Long announcementId) {
        // 스터디 강사 권한 검증
        validateStudyAdminOrInstructor(studyId);

        // 기존 공지가 해당 스터디에 속하는지 확인
        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));
        // 해당 스터디 소속이 아니면 그 스터디 관점에선 존재하지 않는 공지다
        if (!studyId.equals(announcement.getStudy().getId())) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        // 기존 공지의 타입이 Study인지 확인
        if (!announcement.isStudyAnnouncement()) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        adminAnnounceService.deleteAnnouncement(announcementId);
    }

    private void validateStudyAdminOrInstructor(Long studyId) {
        Long currentMemberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 author = memberV3Repository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // memberUtil의 기존 검증 로직을 그대로 활용
        memberUtil.validateStudyAdmin(author, study);
    }
}
