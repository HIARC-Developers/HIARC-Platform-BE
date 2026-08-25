package com.hiarc.hiarc.domain.announcement.application;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.STUDY;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRequestedEvent;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRevokedEvent;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import com.hiarc.hiarc.domain.announcement.dto.request.AdminAnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.*;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.common.Attachment;
import com.hiarc.hiarc.domain.common.Image;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.application.LectureCommandService;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAnnounceService {

    private final AnnouncementRepository announcementRepository;
    private final ImageRepository imageRepository;
    private final AttachmentRepository attachmentRepository;
    private final S3Service s3Service;
    private final MemberUtil memberUtil;
    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final SemesterQueryService semesterQueryService;
    private final LectureCommandService lectureCommandService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public Page<AdminAnnouncementSimpleResponse> searchAnnouncements(
            AdminAnnouncementSearchRequest request, Pageable pageable) {
        return announcementRepository.search(request, pageable);
    }

    @Transactional(readOnly = true)
    public AdminAnnouncementDetailResponse getAnnouncement(
            AdminAnnouncementSearchRequest request, Long announcementId) {
        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        List<String> attachments = attachmentRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Attachment::getSortOrder))
                .map(Attachment::getUrl)
                .toList();

        List<PresignedUrlResponse> images = imageRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Image::getSortOrder))
                .map(image -> new PresignedUrlResponse(
                        image.getResourceKey(), s3Service.generateDownloadPresignedUrl(image.getResourceKey())))
                .toList();

        NeighborAnnouncementDto prev = announcementRepository
                .findFirstByCreatedAtBeforeOrderByCreatedAtDesc(announcement.getCreatedAt())
                .map(NeighborAnnouncementDto::from)
                .orElse(null);
        NeighborAnnouncementDto next = announcementRepository
                .findFirstByCreatedAtAfterOrderByCreatedAtAsc(announcement.getCreatedAt())
                .map(NeighborAnnouncementDto::from)
                .orElse(null);

        return AdminAnnouncementDetailResponse.from(announcement, attachments, images, prev, next);
    }

    @Transactional
    public PresignedUrlResponse getPresignedUrl(String contentType) {
        String resourceKey = generateImageKey(contentType);
        String url = s3Service.generateUploadPresignedUrl(resourceKey, contentType);

        imageRepository.save(Image.createOrphanImage(resourceKey));

        return new PresignedUrlResponse(resourceKey, url);
    }

    private String generateImageKey(String contentType) {
        if (contentType.equals("image/jpeg")) {
            return "images/" + UUID.randomUUID() + ".jpeg";
        } else if (contentType.equals("image/png")) {
            return "images/" + UUID.randomUUID() + ".png";
        } else {
            throw new GeneralException(ErrorStatus.UNSUPPORTED_CONTENT_TYPE);
        }
    }

    @Transactional
    public AdminAnnouncementSimpleResponse createAnnouncement(AnnouncementCreateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Semester semester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        Announcement announcement;
        if (request.announcementType() == STUDY) { // 스터디 공지사항인 경우
            Long studyId = Optional.ofNullable(request.studyId())
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_ASSIGNED));

            Study study = studyRepository
                    .findById(studyId)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

            semester = study.getSemester(); // 스터디 공지사항의 경우 무조건 해당 스터디 학기로 고정.

            memberUtil.validateStudyAdmin(author, study);

            if (request.lectureRound() != null) { // 강의 공지사항인 경우
                // 회차 생성은 study 도메인이 소유한다 — 중복 검사(STUDY_LECTURE_ALREADY_EXISTS)도 그 안에 있다.
                Lecture lecture = lectureCommandService.createLecture(
                        study,
                        request.lectureRound(),
                        request.isPublic(),
                        request.title(),
                        request.scheduleStartAt(),
                        request.scheduleEndAt());

                announcement = Announcement.createLectureAnnouncement(
                        request.title(),
                        request.place(),
                        request.scheduleStartAt(),
                        request.scheduleEndAt(),
                        request.content(),
                        request.isPublic(),
                        semester,
                        study,
                        lecture);
            } else { // 스터디 일반 공지사항인 경우
                announcement = Announcement.createStudyAnnouncement(
                        request.title(),
                        request.place(),
                        request.scheduleStartAt(),
                        request.scheduleEndAt(),
                        request.content(),
                        request.isPublic(),
                        semester,
                        study);
            }
        } else { // 일반 공지사항인 경우
            memberUtil.validateAdmin(author);

            announcement = Announcement.createCommonAnnouncement(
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
                    semester);
        }

        announcementRepository.save(announcement);
        saveImagesAtAnnouncement(announcement, request.imageKeys());
        saveAttachmentsAtAnnouncement(announcement, request.attachmentUrls());

        // 이미지·첨부까지 저장한 뒤에 발행한다 — 리스너가 개수를 세어 본문 안내 문구를 만든다.
        eventPublisher.publishEvent(new AnnouncementSyncRequestedEvent(announcement.getId()));

        return AdminAnnouncementSimpleResponse.from(announcement);
    }

    @Transactional
    protected void saveImagesAtAnnouncement(Announcement announcement, List<String> imageKeys) {
        if (imageKeys == null || imageKeys.isEmpty()) return;

        Map<String, Integer> keyToIndex = IntStream.range(0, imageKeys.size())
                .boxed()
                .collect(Collectors.toMap(imageKeys::get, Function.identity()));

        List<Image> images = imageRepository.findAllByResourceKeyIn(imageKeys);

        images.forEach(image -> {
            Integer order = keyToIndex.get(image.getResourceKey());
            image.setAnnouncementWithOrder(order, announcement);
        });

        imageRepository.saveAll(images);
    }

    @Transactional
    protected void saveAttachmentsAtAnnouncement(Announcement announcement, List<String> attachmentUrls) {
        if (attachmentUrls == null || attachmentUrls.isEmpty()) return;

        Map<String, Integer> keyToIndex = IntStream.range(0, attachmentUrls.size())
                .boxed()
                .collect(Collectors.toMap(attachmentUrls::get, Function.identity()));

        List<Attachment> attachments = attachmentUrls.stream()
                .map(url -> Attachment.createAttachment(keyToIndex.get(url), url, announcement))
                .toList();

        attachmentRepository.saveAll(attachments);
    }

    @Transactional
    public AdminAnnouncementSimpleResponse updateAnnouncement(Long announcementId, AnnouncementUpdateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        if (request.lectureRound() != null && request.announcementType() != STUDY) {
            throw new GeneralException(ErrorStatus.STUDY_NOT_ASSIGNED);
        }

        AnnouncementType requestAnnouncementType =
                request.announcementType() != null ? request.announcementType() : announcement.getAnnouncementType();

        Study requestStudy = request.studyId() != null
                ? studyRepository
                        .findById(request.studyId())
                        .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND))
                : announcement.getStudy();

        // 권한 검증
        if (requestAnnouncementType == STUDY) {
            if (requestStudy == null) {
                throw new GeneralException(ErrorStatus.STUDY_NOT_FOUND);
            }
            memberUtil.validateStudyAdmin(author, requestStudy);
        } else {
            memberUtil.validateAdmin(author);
        }

        if (announcement.isStudyAnnouncement()) { // 원래 스터디 공지인 경우
            if (announcement.getStudy() == requestStudy) { // 동일 스터디 공지 수정인 경우
                if (announcement.isLectureAnnouncement()) { // 원래 강의 공지였다면
                    if (request.lectureRound() == null) { // 강의 참조가 사라진다면 (스터디 일반 공지로 변경된다면)
                        lectureCommandService.deleteLecture(announcement.getLecture());
                    } else if (!request.lectureRound()
                            .equals(announcement.getLecture().getRound())) { // 강의 참조가 바뀐다면
                        Lecture oldLecture = announcement.getLecture();
                        Lecture newLecture = lectureCommandService.createLecture(
                                announcement.getStudy(),
                                request.lectureRound(),
                                request.isPublic(),
                                request.title(),
                                request.scheduleStartAt(),
                                request.scheduleEndAt());
                        lectureCommandService.moveWeeklyStatus(oldLecture, newLecture);
                        lectureCommandService.deleteLecture(oldLecture);
                        announcement.updateLecture(newLecture);
                    }
                    // 강의 참조가 동일하다면 keep going
                } else { // 원래 강의 공지가 아니었던 경우 (스터디 일반 공지였던 경우)
                    if (request.lectureRound() != null) { // 강의 공지로 바뀐다면
                        Lecture lecture = lectureCommandService.createLecture(
                                announcement.getStudy(),
                                request.lectureRound(),
                                request.isPublic(),
                                request.title(),
                                request.scheduleStartAt(),
                                request.scheduleEndAt());
                        announcement.updateLecture(lecture);
                    }
                    // 계속 강의 공지가 아니라면 (스터디 일반 공지라면) keep going
                }
            } else { // 스터디 참조가 바뀐 경우 | 스터디 공지가 아니게 되는 경우
                announcement.updateStudy(null);
                if (announcement.isLectureAnnouncement()) { // 원래 공지가 강의 공지였을 경우 해당 강의 출결/과제 정보 삭제
                    lectureCommandService.deleteLecture(announcement.getLecture());
                }
                if (requestAnnouncementType != STUDY) { // 스터디 공지가 아니게 되는 경우
                    // keep going
                } else { // 스터디 참조가 바뀐 경우
                    announcement.updateStudy(requestStudy);
                    if (request.lectureRound() != null) { // 강의 공지로 변경하는 경우
                        // 이 경로는 이관 전부터 중복 회차를 검사하지 않는다 — 동작을 그대로 옮긴다(PLAN §6.4).
                        Lecture lecture = lectureCommandService.createLectureWithoutRoundCheck(
                                requestStudy,
                                request.lectureRound(),
                                request.isPublic(),
                                request.title(),
                                request.scheduleStartAt(),
                                request.scheduleEndAt());
                        announcement.updateLecture(lecture);
                    }
                    // 스터디 일반 공지로 변경하는 경우 keep going
                }
            }
        } else { // 원래 스터디 공지가 아닌 경우
            if (requestAnnouncementType == STUDY) {
                announcement.updateStudy(requestStudy);
                if (request.lectureRound() != null) { // 강의 공지로 변경하는 경우
                    // 위와 같은 이유로 중복 회차를 검사하지 않는다(PLAN §6.4).
                    Lecture lecture = lectureCommandService.createLectureWithoutRoundCheck(
                            requestStudy,
                            request.lectureRound(),
                            request.isPublic(),
                            request.title(),
                            request.scheduleStartAt(),
                            request.scheduleEndAt());
                    announcement.updateLecture(lecture);
                }
                // 스터디 일반 공지로 변경하는 경우 keep going
            }
            // 계속 스터디 공지가 아닌 경우 keep going
        }

        // 공지사항 기본 정보 업데이트
        announcement.updateCommonDetails(
                request.title(),
                request.place(),
                request.scheduleStartAt(),
                request.scheduleEndAt(),
                request.content(),
                requestAnnouncementType,
                request.isPublic());

        if (requestAnnouncementType != STUDY) {
            // ApplicationForm 업데이트 (일반 공지사항인 경우)
            announcement.updateApplicationForm(
                    request.applicationUrl(), request.applicationStartAt(), request.applicationEndAt());
            // Semester 업데이트
            Semester semester = semesterQueryService
                    .findSemesterFrom(announcement.getCreatedAt())
                    .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
            announcement.updateSemester(semester);
        }

        // Attachment 교체: 기존 것 삭제하고 새로 생성
        if (request.attachmentUrls() != null) {
            attachmentRepository.deleteAllByAnnouncementId(announcement.getId());
            saveAttachmentsAtAnnouncement(announcement, request.attachmentUrls());
        }

        // Image 처리: 기존 key가 전달되면 보존하고 순서에 맞게 수정, 나머지는 삭제하고 새로 생성
        if (request.imageKeys() != null) {
            updateImagesAtAnnouncement(announcement, request.imageKeys());
        }

        // 공개→비공개 전환, 스터디 공지 → 일반 공지 전환도 이 이벤트로 들어간다 — 리스너가 대상 판정을 다시 하고
        // 대상에서 벗어났으면 LinearSolve 에서 회수한다.
        eventPublisher.publishEvent(new AnnouncementSyncRequestedEvent(announcement.getId()));

        return AdminAnnouncementSimpleResponse.from(announcement);
    }

    @Transactional
    protected void updateImagesAtAnnouncement(Announcement announcement, List<String> imageKeys) {
        if (imageKeys == null) { // null이면 수정 안함.
            return;
        }
        if (imageKeys.isEmpty()) { // 비어있으면 이미지 전체 삭제
            List<Image> existingImages = imageRepository.findAllByAnnouncement(announcement);
            for (Image image : existingImages) {
                s3Service.delete(image.getResourceKey());
                imageRepository.delete(image);
            }
            return;
        }

        // 기존 Image 중 전달된 key가 있는 것들은 보존하고 순서 수정
        Map<String, Integer> keyToIndex = IntStream.range(0, imageKeys.size())
                .boxed()
                .collect(Collectors.toMap(imageKeys::get, Function.identity()));

        List<Image> existingImages = imageRepository.findAllByAnnouncement(announcement);
        for (Image image : existingImages) {
            if (!keyToIndex.containsKey(image.getResourceKey())) { // 삭제되었다면
                s3Service.delete(image.getResourceKey());
                imageRepository.delete(image);
            }
        }

        saveImagesAtAnnouncement(announcement, imageKeys);
    }

    @Transactional
    public void deleteAnnouncement(Long announcementId) {
        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        // 리스너는 커밋 후에 돌아 이 엔티티를 다시 읽을 수 없다 — 회수에 필요한 식별자를 삭제 전에 뽑아 둔다.
        String linearSolveStudyId =
                announcement.getStudy() == null ? null : announcement.getStudy().getLinearSolveStudyId();
        String linearSolveNoticeId = announcement.getLinearSolveNoticeId();

        if (announcement.isLectureAnnouncement()) {
            lectureCommandService.deleteLecture(announcement.getLecture());
        }

        attachmentRepository.deleteAllByAnnouncementId(announcementId);

        for (Image image : imageRepository.findAllByAnnouncementId(announcementId)) {
            s3Service.delete(image.getResourceKey());
            imageRepository.delete(image);
        }

        announcementRepository.delete(announcement);

        eventPublisher.publishEvent(
                new AnnouncementSyncRevokedEvent(announcementId, linearSolveStudyId, linearSolveNoticeId));
    }
}
