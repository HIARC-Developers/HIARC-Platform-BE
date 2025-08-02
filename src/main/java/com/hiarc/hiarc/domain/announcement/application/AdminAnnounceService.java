package com.hiarc.hiarc.domain.announcement.application;

import static com.hiarc.hiarc.domain.announcement.domain.AnnouncementType.STUDY;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.dto.request.AnnouncementCreateUpdateRequest;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.common.Attachment;
import com.hiarc.hiarc.domain.common.Image;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import com.hiarc.hiarc.global.s3.S3Service;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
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
    public AnnouncementSimpleResponse createAnnouncement(AnnouncementCreateUpdateRequest request) {
        Long currentMemberId = memberUtil.getCurrentMemberId();
        Member author = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));
        Semester semester =
                semesterUtil.getCurrentSemester().orElseThrow(() -> new RuntimeException("Semester not found"));

        Announcement announcement;
        if (request.announcementType() == STUDY) {
            Study study = studyRepository
                    .findById(request.studyId())
                    .orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));
            memberUtil.validateStudyAdmin(author, study);

            Lecture lecture = Optional.ofNullable(request.lectureRound())
                    .map(round -> lectureRepository
                            .findByRound(round)
                            .orElseThrow(() -> new RuntimeException("존재하지 않는 강의회차 입니다.")))
                    .orElse(null);

            announcement = Announcement.createStudyAnnouncement(
                    request.title(), request.content(), request.isPublic(), semester, study, lecture);
            announcementRepository.save(announcement);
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

        return AnnouncementSimpleResponse.of(announcement);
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
    /*
        @Transactional
        public AnnouncementSimpleResponse updateAnnouncement(Long announcementId, AnnouncementCreateUpdateRequest request) {
            Long currentMemberId = memberUtil.getCurrentMemberId();
            Member author = memberRepository.findById(currentMemberId)
                    .orElseThrow(() -> new NotFoundException(ErrorStatus.MEMBER_NOT_FOUND));

            Announcement announcement = announcementRepository.findById(announcementId)
                    .orElseThrow(() -> new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

            if (announcement.getAnnouncementType() == STUDY) {
                memberUtil.validateStudyAdmin(author, announcement.getStudy());
            } else {
                memberUtil.validateAdmin(author);
            }

            Semester semester = semesterUtil.getCurrentSemester()
                    .orElseThrow(() -> new RuntimeException("Semester not found"));

            announcement.updateCommonFields

            if (request.announcementType() == STUDY) {
                Study study = studyRepository.findById(request.studyId())
                        .orElseThrow(() -> new NotFoundException(ErrorStatus.STUDY_NOT_FOUND));
                memberUtil.validateStudyAdmin(author, study);

                Lecture lecture = Optional.ofNullable(request.lectureRound())
                        .map(round -> lectureRepository.findByRound(round)
                                .orElseThrow(() -> new RuntimeException("존재하지 않는 강의회차 입니다.")))
                        .orElse(null);

                announcement = Announcement.createStudyAnnouncement(
                        request.title(),
                        request.content(),
                        request.isPublic(),
                        semester,
                        study,
                        lecture
                );
                announcementRepository.save(announcement);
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
                        semester
                );
            }
            announcementRepository.save(announcement);
            saveImagesAtAnnouncement(announcement, request.imageKeys());
            saveAttachmentsAtAnnouncement(announcement, request.attachmentUrls());

            return AnnouncementSimpleResponse.of(announcement);
        }
    */

    // Todo: Attachment 등 연관관계 엔티티 지워야 함.
    @Transactional
    public void deleteAnnouncement(Long id) throws NotFoundException {
        if (!announcementRepository.existsById(id)) {
            throw new NotFoundException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }
        announcementRepository.deleteById(id);
    }
}
