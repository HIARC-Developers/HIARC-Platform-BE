package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.common.Attachment;
import com.hiarc.hiarc.domain.common.Image;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.request.RoundAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.response.*;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentStudyService {

    private final MemberV3Repository memberV3Repository;
    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final LectureRepository lectureRepository;
    // 크로스 모듈 읽기 의존: 강의(회차) 상세·이전/다음 공지 조합 조회 전용. 공지 쓰기는 announcement 모듈 소유
    private final AnnouncementRepository announcementRepository;
    private final AttachmentRepository attachmentRepository;
    private final ImageRepository imageRepository;
    private final S3Service s3Service;
    private final MemberUtil memberUtil;

    @Transactional(readOnly = true)
    public RoundAssignmentResponse getRoundAssignment(Long studyId, Integer round) {
        MemberV3 member = memberUtil.getCurrentMemberOrThrow();

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        if (!study.isInstructedBy(member) && member.getMemberRole() != MemberRole.ADMIN) {
            studentRepository
                    .findByMemberAndStudy(member, study)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.NOT_APPLIED_STUDY));
        }

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        if (!lecture.isAssignmentExist()) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_ASSIGNMENT_NOT_FOUND);
        }

        return RoundAssignmentResponse.from(lecture.getAssignment());
    }

    @Transactional
    public void attendRound(Long studyId, Integer round, RoundAttendanceRequest request) {
        MemberV3 member = memberUtil.getCurrentMemberOrThrow();

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.NOT_APPLIED_STUDY));

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        if (lecture.getAttendanceCode() == null) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_ATTENDANCE);
        }

        if (lecture.getAttendanceDeadline() == null || LocalDateTime.now().isAfter(lecture.getAttendanceDeadline())) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_ATTENDANCE);
        }

        if (!request.code().equals(lecture.getAttendanceCode())) {
            throw new GeneralException(ErrorStatus.INVALID_ATTENDANCE_CODE);
        }

        student.checkAttendance(round, true);
    }

    @Transactional(readOnly = true)
    public CurrentStudyForAttendanceResponse findCurrentLectureForAttendance() {
        MemberV3 member = memberUtil.getCurrentMemberOrThrow();

        // 현재 로그인한 member의 student가 속한 스터디의 강의 중 attendanceDeadline이 현재 시간 이하인 강의 조회
        List<Lecture> currentLectures =
                lectureRepository.findCurrentLecturesForAttendanceByMember(member, LocalDateTime.now());

        List<Lecture> availableLectures = currentLectures.stream()
                .filter(lecture -> {
                    Student student = studentRepository
                            .findByMemberAndStudy(member, lecture.getStudy())
                            .orElse(null);
                    if (student == null) return false;

                    return !student.getAttendance().isActive(lecture.getRound());
                })
                .toList();

        if (availableLectures.isEmpty()) {
            throw new GeneralException(ErrorStatus.NO_CURRENT_LECTURE_FOR_ATTENDANCE);
        }

        // attendanceDeadline이 가장 최근인 강의를 첫 번째로 반환 (이미 쿼리에서 ASC로 정렬됨)
        Lecture currentLecture = availableLectures.get(0);
        Study study = currentLecture.getStudy();

        return new CurrentStudyForAttendanceResponse(
                study.getId(), study.getName(), currentLecture.getRound(), currentLecture.getTitle());
    }

    @Transactional(readOnly = true)
    public MyStudyDetailResponse getMyStudyDetail(Long studyId) {
        Long memberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 member = memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.NOT_APPLIED_STUDY));

        List<RoundStatusDto> roundStatuses = lectureRepository.findAllByStudy(study).stream()
                .sorted(Comparator.comparing(Lecture::getRound))
                .map(lecture -> new RoundStatusDto(
                        lecture.getRound(),
                        student.getAttendance().isActive(lecture.getRound()),
                        student.getAssignment().isActive(lecture.getRound())))
                .toList();

        return MyStudyDetailResponse.of(study, roundStatuses);
    }

    @Transactional(readOnly = true)
    public AnnouncementDetailResponse getLectureDetail(Long studyId, Integer round) {
        Long memberId = memberUtil.getCurrentMemberIdOrThrow();
        MemberV3 member = memberV3Repository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Announcement announcement = announcementRepository.findByStudyIdAndLectureRoundAndAnnouncementType(
                studyId, round, AnnouncementType.STUDY);

        if (announcement == null) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        boolean isInstructor = study.isInstructedBy(member);
        boolean isAdmin = member.getMemberRole() == MemberRole.ADMIN;

        if (!announcement.getIsPublic() && !isInstructor && !isAdmin) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }

        if (!isInstructor && !isAdmin) {
            studentRepository
                    .findByMemberAndStudy(member, study)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.NOT_APPLIED_STUDY));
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

        return AnnouncementDetailResponse.from(
                announcement,
                attachments,
                images,
                getPreviousLecture(studyId, announcement.getId(), member, study, round),
                getNextLecture(studyId, announcement.getId(), member, study, round));
    }

    private NeighborAnnouncementDto getPreviousLecture(
            Long studyId, Long currentAnnouncementId, MemberV3 currentMember, Study study, Integer round) {
        Announcement currentAnnouncement =
                announcementRepository.findById(currentAnnouncementId).orElse(null);
        if (currentAnnouncement == null) return null;

        List<Announcement> previousAnnouncements;

        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN || study.isInstructedBy(currentMember))) {

            previousAnnouncements =
                    announcementRepository.findPreviousLectureAnnouncements(studyId, AnnouncementType.STUDY, round);
        } else {
            previousAnnouncements = announcementRepository.findPreviousPublicLectureAnnouncements(
                    studyId, AnnouncementType.STUDY, round);
        }

        if (!previousAnnouncements.isEmpty()) {
            Announcement prev = previousAnnouncements.get(0);
            return new NeighborAnnouncementDto(
                    prev.getId(),
                    prev.getTitle(),
                    prev.getStudy() != null ? prev.getStudy().getId() : null,
                    prev.getStudy() != null ? prev.getStudy().getName() : null,
                    prev.getLecture() != null ? prev.getLecture().getRound() : null);
        }
        return null;
    }

    private NeighborAnnouncementDto getNextLecture(
            Long studyId, Long currentAnnouncementId, MemberV3 currentMember, Study study, Integer round) {
        Announcement currentAnnouncement =
                announcementRepository.findById(currentAnnouncementId).orElse(null);
        if (currentAnnouncement == null) return null;

        List<Announcement> nextAnnouncements;

        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN || study.isInstructedBy(currentMember))) {

            nextAnnouncements =
                    announcementRepository.findNextLectureAnnouncements(studyId, AnnouncementType.STUDY, round);
        } else {
            nextAnnouncements =
                    announcementRepository.findNextPublicLectureAnnouncements(studyId, AnnouncementType.STUDY, round);
        }

        if (!nextAnnouncements.isEmpty()) {
            Announcement next = nextAnnouncements.get(0);
            return new NeighborAnnouncementDto(
                    next.getId(),
                    next.getTitle(),
                    next.getStudy() != null ? next.getStudy().getId() : null,
                    next.getStudy() != null ? next.getStudy().getName() : null,
                    next.getLecture() != null ? next.getLecture().getRound() : null);
        }
        return null;
    }
}
