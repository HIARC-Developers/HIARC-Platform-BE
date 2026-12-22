package com.hiarc.hiarc.domain.announcement.application;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.STUDY;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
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
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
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
    private final MemberV3Repository memberV3Repository;
    private final StudyRepository studyRepository;
    private final SemesterQueryService semesterQueryService;
    private final LectureCommandService lectureCommandService;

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
        Long currentMemberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 author = memberV3Repository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Semester semester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        Announcement announcement;
        if (request.announcementType() == STUDY) {
            Long studyId = Optional.ofNullable(request.studyId())
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_ASSIGNED));

            Study study = studyRepository
                    .findById(studyId)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

            semester = study.getSemester(); // 스터디 공지의 학기는 항상 해당 스터디 학기로 고정

            memberUtil.validateStudyAdmin(author, study);

            if (request.lectureRound() != null) {
                // 회차 생성과 중복 검사(STUDY_LECTURE_ALREADY_EXISTS)는 study 도메인 소유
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
            } else {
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
        } else {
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
        Long currentMemberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 author = memberV3Repository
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

        if (requestAnnouncementType == STUDY) {
            if (requestStudy == null) {
                throw new GeneralException(ErrorStatus.STUDY_NOT_FOUND);
            }
            memberUtil.validateStudyAdmin(author, requestStudy);
        } else {
            memberUtil.validateAdmin(author);
        }

        if (announcement.isStudyAnnouncement()) {
            if (announcement.getStudy() == requestStudy) {
                if (announcement.isLectureAnnouncement()) {
                    if (request.lectureRound() == null) {
                        lectureCommandService.deleteLecture(announcement.getLecture());
                    } else if (!request.lectureRound()
                            .equals(announcement.getLecture().getRound())) { // 강의 참조 변경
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
                } else {
                    if (request.lectureRound() != null) {
                        Lecture lecture = lectureCommandService.createLecture(
                                announcement.getStudy(),
                                request.lectureRound(),
                                request.isPublic(),
                                request.title(),
                                request.scheduleStartAt(),
                                request.scheduleEndAt());
                        announcement.updateLecture(lecture);
                    }
                }
            } else { // 스터디 참조가 바뀌거나 스터디 공지가 아니게 되는 경우
                announcement.updateStudy(null);
                if (announcement.isLectureAnnouncement()) { // 원래 공지가 강의 공지였을 경우 해당 강의 출결/과제 정보 삭제
                    lectureCommandService.deleteLecture(announcement.getLecture());
                }
                if (requestAnnouncementType != STUDY) {
                    // 추가 처리 없음
                } else {
                    announcement.updateStudy(requestStudy);
                    if (request.lectureRound() != null) {
                        // 이 경로는 원래 중복 회차를 검사하지 않으므로 기존 동작 유지
                        Lecture lecture = lectureCommandService.createLectureWithoutRoundCheck(
                                requestStudy,
                                request.lectureRound(),
                                request.isPublic(),
                                request.title(),
                                request.scheduleStartAt(),
                                request.scheduleEndAt());
                        announcement.updateLecture(lecture);
                    }
                }
            }
        } else {
            if (requestAnnouncementType == STUDY) {
                announcement.updateStudy(requestStudy);
                if (request.lectureRound() != null) {
                    // 위 경로와 같은 이유로 중복 회차를 검사하지 않음
                    Lecture lecture = lectureCommandService.createLectureWithoutRoundCheck(
                            requestStudy,
                            request.lectureRound(),
                            request.isPublic(),
                            request.title(),
                            request.scheduleStartAt(),
                            request.scheduleEndAt());
                    announcement.updateLecture(lecture);
                }
            }
        }

        announcement.updateCommonDetails(
                request.title(),
                request.place(),
                request.scheduleStartAt(),
                request.scheduleEndAt(),
                request.content(),
                requestAnnouncementType,
                request.isPublic());

        if (requestAnnouncementType != STUDY) {
            announcement.updateApplicationForm(
                    request.applicationUrl(), request.applicationStartAt(), request.applicationEndAt());
            Semester semester = semesterQueryService
                    .findSemesterFrom(announcement.getCreatedAt())
                    .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
            announcement.updateSemester(semester);
        }

        if (request.attachmentUrls() != null) {
            attachmentRepository.deleteAllByAnnouncementId(announcement.getId());
            saveAttachmentsAtAnnouncement(announcement, request.attachmentUrls());
        }

        // Image 처리: 기존 key가 전달되면 보존하고 순서에 맞게 수정, 나머지는 삭제하고 새로 생성
        if (request.imageKeys() != null) {
            updateImagesAtAnnouncement(announcement, request.imageKeys());
        }

        return AdminAnnouncementSimpleResponse.from(announcement);
    }

    @Transactional
    protected void updateImagesAtAnnouncement(Announcement announcement, List<String> imageKeys) {
        if (imageKeys == null) {
            return;
        }
        if (imageKeys.isEmpty()) {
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
            if (!keyToIndex.containsKey(image.getResourceKey())) {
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

        if (announcement.isLectureAnnouncement()) {
            lectureCommandService.deleteLecture(announcement.getLecture());
        }

        attachmentRepository.deleteAllByAnnouncementId(announcementId);

        for (Image image : imageRepository.findAllByAnnouncementId(announcementId)) {
            s3Service.delete(image.getResourceKey());
            imageRepository.delete(image);
        }

        announcementRepository.delete(announcement);
    }
}
