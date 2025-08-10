package com.hiarc.hiarc.domain.announcement.application;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.LECTURE;
import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.STUDY;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import com.hiarc.hiarc.domain.announcement.dto.request.AdminAnnouncementSearchRequest;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.*;
import com.hiarc.hiarc.domain.common.Attachment;
import com.hiarc.hiarc.domain.common.Image;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import com.hiarc.hiarc.global.s3.S3Service;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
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
    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final LectureRepository lectureRepository;
    private final SemesterUtil semesterUtil;
    private final StudyMemberRepository studyMemberRepository;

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
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        List<String> attachments = attachmentRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Attachment::getSortOrder))
                .map(Attachment::getUrl)
                .toList();

        List<String> images = imageRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Image::getSortOrder))
                .map(image -> s3Service.generateDownloadPresignedUrl(image.getResourceKey()))
                .toList();

        NeighborAnnouncementDto prev = announcementRepository.findPrevAnnouncement(request, announcement);
        NeighborAnnouncementDto next = announcementRepository.findNextAnnouncement(request, announcement);

        return AdminAnnouncementDetailResponse.from(announcement, attachments, images, prev, next);
    }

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
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        List<String> attachments = attachmentRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Attachment::getSortOrder))
                .map(Attachment::getUrl)
                .toList();

        List<String> images = imageRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Image::getSortOrder))
                .map(image -> s3Service.generateDownloadPresignedUrl(image.getResourceKey()))
                .toList();

        NeighborAnnouncementDto prev = announcementRepository.findPrevAnnouncement(request, announcement);
        NeighborAnnouncementDto next = announcementRepository.findNextAnnouncement(request, announcement);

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
            throw new RuntimeException("Unsupported content type: " + contentType);
        }
    }

    @Transactional
    public AdminAnnouncementSimpleResponse createAnnouncement(AnnouncementCreateUpdateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
        Semester semester =
                semesterUtil.getCurrentSemester().orElseThrow(() -> new RuntimeException("Semester not found"));

        Announcement announcement;
        if (request.announcementType() == LECTURE) {
            Study study = Optional.ofNullable(request.studyId())
                    .map(studyId -> studyRepository
                            .findById(studyId)
                            .orElseThrow(() -> new RuntimeException("존재하지 않는 스터디 입니다.")))
                    .orElseThrow(() -> new RuntimeException("스터디가 할당되지 않았습니다."));

            memberUtil.validateStudyAdmin(author, study);

            if (request.lectureRound() == null) {
                throw new RuntimeException("강의가 할당되지 않았습니다.");
            }
            if (lectureRepository.findByRound(request.lectureRound()).isPresent()) {
                throw new RuntimeException("이미 강의가 존재합니다.");
            }

            // Todo: createLecture, save(lecture)

            announcement = Announcement.createLectureAnnouncement(
                    request.title(), request.content(), request.isPublic(), semester, study, null);

        } else if (request.announcementType() == STUDY) {
            Study study = Optional.ofNullable(request.studyId())
                    .map(studyId -> studyRepository
                            .findById(studyId)
                            .orElseThrow(() -> new RuntimeException("존재하지 않는 스터디 입니다.")))
                    .orElseThrow(() -> new RuntimeException("스터디가 할당되지 않았습니다."));

            memberUtil.validateStudyAdmin(author, study);

            announcement = Announcement.createStudyAnnouncement(
                    request.title(), request.content(), request.isPublic(), semester, study);
        } else {
            memberUtil.validateAdmin(author);

            announcement = Announcement.createCommonAnnouncement(
                    request.title(),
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

    // Todo: 미완
    @Transactional
    public AdminAnnouncementSimpleResponse updateAnnouncement(
            Long announcementId, AnnouncementCreateUpdateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        if (announcement.getAnnouncementType() == STUDY) {
            memberUtil.validateStudyAdmin(author, announcement.getStudy());
        } else {
            memberUtil.validateAdmin(author);
        }

        announcement.update(request.title(), request.content(), request.announcementType(), request.isPublic());

        // TODO: 연관관계 편의 메서드 리팩토링 필요
        // saveImagesAtAnnouncement(announcement, request.imageKeys());
        // saveAttachmentsAtAnnouncement(announcement, request.attachmentUrls());

        return AdminAnnouncementSimpleResponse.from(announcement);
    }

    @Transactional
    public void deleteAnnouncement(Long announcementId) {
        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        attachmentRepository.deleteAllByAnnouncementId(announcementId);

        for (Image image : imageRepository.findAllByAnnouncementId(announcementId)) {
            s3Service.delete(image.getResourceKey());
            imageRepository.delete(image);
        }

        announcementRepository.delete(announcement);
    }
}
