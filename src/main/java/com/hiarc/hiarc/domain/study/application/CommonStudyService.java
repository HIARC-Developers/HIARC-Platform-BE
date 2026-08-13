package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.Announcement;
import com.hiarc.hiarc.domain.announcement.domain.AnnouncementType;
import com.hiarc.hiarc.domain.announcement.dto.NeighborAnnouncementDto;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.PresignedUrlResponse;
import com.hiarc.hiarc.domain.common.Attachment;
import com.hiarc.hiarc.domain.common.Image;
import com.hiarc.hiarc.domain.common.dao.AttachmentRepository;
import com.hiarc.hiarc.domain.common.dao.ImageRepository;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.event.StudyProvisionRequestedEvent;
import com.hiarc.hiarc.domain.study.dto.response.*;
import com.hiarc.hiarc.domain.study.dto.response.LectureSimpleResponse;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.*;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CommonStudyService {

    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final SemesterQueryService semesterQueryService;
    private final MemberUtil memberUtil;
    private final LectureRepository lectureRepository;
    // 크로스 모듈 읽기 의존(§1 허용 방향): 스터디 화면의 공지 목록·상세 조합 조회 전용.
    // 공지 쓰기(CRUD)는 M5-1부터 announcement 모듈(InstructorAnnounceService)이 소유한다.
    private final AnnouncementRepository announcementRepository;
    private final AttachmentRepository attachmentRepository;
    private final ImageRepository imageRepository;
    private final S3Service s3Service;
    private final ApplicationEventPublisher eventPublisher;

    // 로그인하지 않은 사용자라면 isEnrolled == null
    // 로그인 한 사용자라면 수강 상태에 따라 isEnrolled 달라짐.
    @Transactional(readOnly = true)
    public List<PublicStudyResponse> getPublicStudy() {
        Semester currentSemester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        List<Study> publicStudies = studyRepository.findBySemester(currentSemester).stream()
                .filter(study -> study.getStudyStatus() != ActiveStatus.PREPARING)
                .toList();

        Member member = memberUtil.getCurrentMember().orElse(null);

        return publicStudies.stream()
                .sorted(Comparator.comparingInt(s -> s.getStudyStatus().ordinal()))
                .map(study -> {
                    Boolean isEnrolled = null;
                    if (member != null) {
                        Optional<Student> student = studentRepository.findByMemberAndStudy(member, study);
                        isEnrolled = student.isPresent();
                    }
                    return PublicStudyResponse.from(study, isEnrolled);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MyStudyResponse> getMyStudyInfo(Boolean isCurrent) {
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        Set<Study> studySet = studentRepository.findByMemberId(memberId).stream()
                .map(Student::getStudy)
                .collect(Collectors.toSet());
        studySet.addAll(studyRepository.findByInstructorId(memberId));

        Semester currentSemester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
        Member currentMember = memberUtil.getCurrentMember().orElse(null);

        if (isCurrent == null || isCurrent) {
            return studySet.stream()
                    .filter(s -> s.getSemester().equals(currentSemester))
                    .filter(s -> s.getStudyStatus() != ActiveStatus.PREPARING)
                    .sorted(Comparator.comparing(Study::getId))
                    .map(s -> MyStudyResponse.from(s, currentMember))
                    .toList();
        }
        return studySet.stream()
                .filter(s -> !s.getSemester().equals(currentSemester))
                .filter(s -> s.getStudyStatus() != ActiveStatus.PREPARING)
                .sorted(Comparator.comparing(Study::getId))
                .map(s -> MyStudyResponse.from(s, currentMember))
                .toList();
    }

    @Transactional(readOnly = true)
    public StudyDetailResponse getStudyDetail(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Member currentMember = memberUtil.getCurrentMember().orElse(null);

        // 로그인 안함
        if (currentMember == null) {
            if (study.getStudyStatus() == ActiveStatus.PREPARING) {
                throw new GeneralException(ErrorStatus.FORBIDDEN);
            }
            return StudyDetailResponse.from(study, false, false);
        }

        Semester currentSemester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));

        // 강사임
        if (study.getInstructor().equals(currentMember)) {
            if (study.getStudyStatus() == ActiveStatus.PREPARING && currentMember.getMemberRole() != MemberRole.ADMIN) {
                throw new GeneralException(ErrorStatus.FORBIDDEN);
            }
            if (study.getSemester().equals(currentSemester)) {
                return StudyDetailResponse.from(study, true, false);
            } else { // 강사 학기가 끝난 경우 학생 뷰와 동일하게 보여져야 함.
                return StudyDetailResponse.from(study, false, true);
            }
        }

        // 수강생 아님
        if (studentRepository.findByMemberAndStudy(currentMember, study).isEmpty()) {
            if (study.getStudyStatus() == ActiveStatus.PREPARING && currentMember.getMemberRole() != MemberRole.ADMIN) {
                throw new GeneralException(ErrorStatus.FORBIDDEN);
            }
            return StudyDetailResponse.from(study, false, false);
        }

        // 수강생임
        if (study.getStudyStatus() == ActiveStatus.PREPARING && currentMember.getMemberRole() != MemberRole.ADMIN) {
            throw new GeneralException(ErrorStatus.FORBIDDEN);
        }
        return StudyDetailResponse.from(study, false, true);
    }

    @Transactional
    public void applyToStudy(Long studyId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        if (!study.isRecruitingNow()) {
            throw new GeneralException(ErrorStatus.STUDY_NOT_RECRUITING);
        }

        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));

        if (member.getMemberRole() == MemberRole.GUEST || member.getMemberRole() == MemberRole.ASSOCIATE) {
            throw new GeneralException(ErrorStatus.STUDY_NOT_MEMBER);
        }

        if (studentRepository.findByMemberAndStudy(member, study).isPresent()) {
            throw new GeneralException(ErrorStatus.STUDY_APPLICATION_NOT_ALLOWED);
        }

        studentRepository.save(Student.createStudent(member, study));

        // 스터디원이 늘었으니 LinearSolve 명단을 다시 보낸다. 비공개 스터디면 리스너가 걸러 낸다(D28).
        eventPublisher.publishEvent(new StudyProvisionRequestedEvent(studyId));
    }

    @Transactional(readOnly = true)
    public Page<AllStudyResponse> getAllStudies(Long semesterId, String studyName, Pageable pageable) {
        return studyRepository.findAllWithInstructor(semesterId, studyName, pageable);
    }

    @Transactional(readOnly = true)
    public List<LectureSimpleResponse> getAllLectures(Long studyId) {
        Study currentStudy =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Member currentMember = memberUtil.getCurrentMember().orElse(null);

        // 해당 스터디의 강사 또는 관리자라면
        // 해당 Study의 Lecture 모두 조회
        // lecture.round 순으로 정렬
        // Boolean isAttendanceCompleted는 nullable
        // Boolean isAssignmentCompleted는 nullable
        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN
                        || currentStudy.getInstructor().equals(currentMember))) {

            return lectureRepository.findAllByStudy(currentStudy).stream()
                    .sorted(Comparator.comparing(Lecture::getRound))
                    .map(lecture -> {
                        Announcement announcement =
                                announcementRepository.findByStudyIdAndLectureRoundAndAnnouncementType(
                                        studyId, lecture.getRound(), AnnouncementType.STUDY);
                        return new LectureSimpleResponse(
                                announcement.getId(),
                                lecture.getRound(),
                                lecture.getTitle(),
                                announcement.getPlace(),
                                lecture.getAttendanceCode() != null,
                                null, // isAttendanceCompleted는 nullable
                                lecture.getAssignment() != null,
                                null // isAssignmentCompleted는 nullable
                                );
                    })
                    .collect(Collectors.toList());
        }

        // 해당 스터디의 학생이라면
        // 해당 Study의 Lecture 중 isPublic == true인 것 모두 조회
        // lecture.round 순으로 정렬
        if (currentMember != null && studentRepository.existsByStudyIdAndMemberId(studyId, currentMember.getId())) {

            Student student = studentRepository
                    .findByMemberAndStudy(currentMember, currentStudy)
                    .orElse(null);

            return lectureRepository.findAllByStudy(currentStudy).stream()
                    .filter(lecture -> Boolean.TRUE.equals(lecture.getIsPublic()))
                    .sorted(Comparator.comparing(Lecture::getRound))
                    .map(lecture -> {
                        Announcement announcement =
                                announcementRepository.findByStudyIdAndLectureRoundAndAnnouncementType(
                                        studyId, lecture.getRound(), AnnouncementType.STUDY);
                        return new LectureSimpleResponse(
                                announcement.getId(),
                                lecture.getRound(),
                                lecture.getTitle(),
                                announcement.getPlace(),
                                lecture.getAttendanceCode() != null,
                                student != null ? student.getAttendance().isActive(lecture.getRound()) : null,
                                lecture.getAssignment() != null,
                                student != null ? student.getAssignment().isActive(lecture.getRound()) : null);
                    })
                    .collect(Collectors.toList());
        }

        // 해당 스터디에 참여하지 않았다면
        // 해당 Study의 Lecture 중 isPublic == true인 것 모두 조회
        // lecture.round 순으로 정렬
        // Boolean isAttendanceCodeExist는 nullable
        // Boolean isAttendanceCompleted는 nullable
        // Boolean isAssignmentExist는 nullable
        // Boolean isAssignmentCompleted는 nullable
        return lectureRepository.findAllByStudy(currentStudy).stream()
                .filter(lecture -> Boolean.TRUE.equals(lecture.getIsPublic()))
                .sorted(Comparator.comparing(Lecture::getRound))
                .map(lecture -> {
                    Announcement announcement = announcementRepository.findByStudyIdAndLectureRoundAndAnnouncementType(
                            studyId, lecture.getRound(), AnnouncementType.STUDY);
                    return new LectureSimpleResponse(
                            announcement.getId(),
                            lecture.getRound(),
                            lecture.getTitle(),
                            announcement.getPlace(),
                            lecture.getAttendanceCode() != null,
                            null, // isAttendanceCompleted는 nullable
                            lecture.getAssignment() != null,
                            null // isAssignmentCompleted는 nullable
                            );
                })
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public Page<AnnouncementSimpleResponse> getAllStudyAnnouncements(Long studyId, Pageable pageable) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Member currentMember = memberUtil.getCurrentMember().orElse(null);

        // 강사 또는 관리자라면 모든 공지 조회 (비공개 포함)
        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN
                        || study.getInstructor().equals(currentMember))) {

            // isPublic = null로 설정하여 모든 공지 조회
            return announcementRepository.findStudyAnnouncements(studyId, null, pageable);
        }

        // 일반 사용자라면 공개된 공지만 조회
        return announcementRepository.findStudyAnnouncements(studyId, true, pageable);
    }

    @Transactional(readOnly = true)
    public AnnouncementDetailResponse getStudyAnnouncementDetail(Long studyId, Long announcementId) {
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Announcement announcement = announcementRepository
                .findById(announcementId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND));

        // 공지가 해당 스터디에 속하지 않으면 예외
        if (!studyId.equals(announcement.getStudy().getId())) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        // STUDY 타입 공지가 아니면 예외
        if (announcement.getAnnouncementType() != AnnouncementType.STUDY) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        Member currentMember = memberUtil.getCurrentMember().orElse(null);

        // 강사 또는 관리자가 아니고, 비공개 공지라면 예외
        if (!announcement.getIsPublic()
                && (currentMember == null
                        || (currentMember.getMemberRole() != MemberRole.ADMIN
                                && !study.getInstructor().equals(currentMember)))) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        // 이웃 공지 조회 (이전/다음)
        NeighborAnnouncementDto prev = getPreviousAnnouncement(studyId, announcementId, currentMember, study);
        NeighborAnnouncementDto next = getNextAnnouncement(studyId, announcementId, currentMember, study);

        List<String> attachments = attachmentRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Attachment::getSortOrder))
                .map(Attachment::getUrl)
                .toList();
        List<PresignedUrlResponse> images = imageRepository.findAllByAnnouncement(announcement).stream()
                .sorted(Comparator.comparing(Image::getSortOrder))
                .map(image -> new PresignedUrlResponse(
                        image.getResourceKey(), s3Service.generateDownloadPresignedUrl(image.getResourceKey())))
                .toList();

        return AnnouncementDetailResponse.from(announcement, attachments, images, prev, next);
    }

    private NeighborAnnouncementDto getPreviousAnnouncement(
            Long studyId, Long currentAnnouncementId, Member currentMember, Study study) {
        Announcement currentAnnouncement =
                announcementRepository.findById(currentAnnouncementId).orElse(null);
        if (currentAnnouncement == null) return null;

        List<Announcement> previousAnnouncements;

        // 강사 또는 관리자라면 모든 공지에서 이전 공지 조회
        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN
                        || study.getInstructor().equals(currentMember))) {

            previousAnnouncements = announcementRepository.findPreviousStudyAnnouncements(
                    studyId, AnnouncementType.STUDY, currentAnnouncement.getCreatedAt());
        } else {
            // 일반 사용자라면 공개된 공지에서만 이전 공지 조회
            previousAnnouncements = announcementRepository.findPreviousPublicStudyAnnouncements(
                    studyId, AnnouncementType.STUDY, currentAnnouncement.getCreatedAt());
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

    private NeighborAnnouncementDto getNextAnnouncement(
            Long studyId, Long currentAnnouncementId, Member currentMember, Study study) {
        Announcement currentAnnouncement =
                announcementRepository.findById(currentAnnouncementId).orElse(null);
        if (currentAnnouncement == null) return null;

        List<Announcement> nextAnnouncements;

        // 강사 또는 관리자라면 모든 공지에서 다음 공지 조회
        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN
                        || study.getInstructor().equals(currentMember))) {

            nextAnnouncements = announcementRepository.findNextStudyAnnouncements(
                    studyId, AnnouncementType.STUDY, currentAnnouncement.getCreatedAt());
        } else {
            // 일반 사용자라면 공개된 공지에서만 다음 공지 조회
            nextAnnouncements = announcementRepository.findNextPublicStudyAnnouncements(
                    studyId, AnnouncementType.STUDY, currentAnnouncement.getCreatedAt());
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
