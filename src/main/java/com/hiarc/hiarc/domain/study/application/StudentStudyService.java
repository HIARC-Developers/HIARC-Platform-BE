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
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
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

    private final MemberRepository memberRepository;
    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final LectureRepository lectureRepository;
    // 크로스 모듈 읽기 의존(§1 허용 방향): 강의(회차) 상세·이전/다음 공지 조합 조회 전용.
    // 공지 쓰기(CRUD)는 M5-1부터 announcement 모듈(InstructorAnnounceService)이 소유한다.
    private final AnnouncementRepository announcementRepository;
    private final AttachmentRepository attachmentRepository;
    private final ImageRepository imageRepository;
    private final S3Service s3Service;
    private final MemberUtil memberUtil;

    @Transactional(readOnly = true)
    public RoundAssignmentResponse getRoundAssignment(Long studyId, Integer round) {
        Member member = memberUtil.getCurrentMember().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 강사도 아니고 운영진도 아닐 경우, 수강생인지 확인
        if (!study.getInstructor().equals(member) && member.getMemberRole() != MemberRole.ADMIN) {
            studentRepository
                    .findByMemberAndStudy(member, study)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_MEMBER));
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
        Member member = memberUtil.getCurrentMember().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_MEMBER));

        Lecture lecture = lectureRepository
                .findByStudyAndRound(study, round)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_FOUND));

        // 출결이 생성되지 않았다면 예외
        if (lecture.getAttendanceCode() == null) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_ATTENDANCE);
        }

        // 출결 입력 시간이 아니라면 예외
        if (lecture.getAttendanceDeadline() == null || LocalDateTime.now().isAfter(lecture.getAttendanceDeadline())) {
            throw new GeneralException(ErrorStatus.STUDY_LECTURE_NOT_ATTENDANCE);
        }

        // 출결번호가 틀리다면 예외
        if (!request.code().equals(lecture.getAttendanceCode())) {
            throw new GeneralException(ErrorStatus.INVALID_ATTENDANCE_CODE);
        }

        // 출결 성공
        student.checkAttendance(round, true);
    }

    @Transactional(readOnly = true)
    public CurrentStudyForAttendanceResponse findCurrentLectureForAttendance() {
        Member member = memberUtil.getCurrentMember().orElseThrow(() -> new GeneralException(ErrorStatus.FORBIDDEN));

        // 현재 로그인한 member의 student가 속한 스터디의 강의 중 attendanceDeadline이 현재 시간 이하인 강의 조회
        List<Lecture> currentLectures =
                lectureRepository.findCurrentLecturesForAttendanceByMember(member, LocalDateTime.now());

        // 출석하지 않은 강의만 필터링
        List<Lecture> availableLectures = currentLectures.stream()
                .filter(lecture -> {
                    Student student = studentRepository
                            .findByMemberAndStudy(member, lecture.getStudy())
                            .orElse(null);
                    if (student == null) return false;

                    // 해당 회차에 아직 출석하지 않은 강의만 포함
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
        // 1. 현재 사용자 정보와 스터디 정보 조회
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 2. 스터디 참여 정보(Student) 조회 -> WeeklyStatus를 가져오기 위함
        Student student = studentRepository
                .findByMemberAndStudy(member, study)
                .orElseThrow(() -> new GeneralException(ErrorStatus.NOT_APPLIED_STUDY)); // 스터디에 참여하지 않은 경우 예외 처리

        List<RoundStatusDto> roundStatuses = lectureRepository.findAllByStudy(study).stream()
                .sorted(Comparator.comparing(Lecture::getRound))
                .map(lecture -> new RoundStatusDto(
                        lecture.getRound(),
                        student.getAttendance().isActive(lecture.getRound()),
                        student.getAssignment().isActive(lecture.getRound())))
                .toList();

        // 3. 최종 DTO로 변환하여 반환
        return MyStudyDetailResponse.of(study, roundStatuses);
    }

    @Transactional(readOnly = true)
    public AnnouncementDetailResponse getLectureDetail(Long studyId, Integer round) {
        // 1. 현재 사용자 정보와 스터디 정보 조회
        Long memberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Study study =
                studyRepository.findById(studyId).orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));

        // 2. 강의 공지 조회
        Announcement announcement = announcementRepository.findByStudyIdAndLectureRoundAndAnnouncementType(
                studyId, round, AnnouncementType.STUDY);

        if (announcement == null) {
            throw new GeneralException(ErrorStatus.ANNOUNCEMENT_NOT_FOUND);
        }

        // 3. 접근 권한 검증
        // 강사 또는 관리자라면 비공개 강의도 조회 가능
        boolean isInstructor = study.getInstructor().equals(member);
        boolean isAdmin = member.getMemberRole() == MemberRole.ADMIN;

        if (!announcement.getIsPublic() && !isInstructor && !isAdmin) {
            throw new GeneralException(ErrorStatus.ACCESS_DENIED);
        }

        // 4. 스터디 참여자라면 접근 가능
        if (!isInstructor && !isAdmin) {
            studentRepository
                    .findByMemberAndStudy(member, study)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_MEMBER));
        }

        // 5. 첨부파일과 이미지 조회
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
            Long studyId, Long currentAnnouncementId, Member currentMember, Study study, Integer round) {
        Announcement currentAnnouncement =
                announcementRepository.findById(currentAnnouncementId).orElse(null);
        if (currentAnnouncement == null) return null;

        List<Announcement> previousAnnouncements;

        // 강사 또는 관리자라면 모든 공지에서 이전 공지 조회
        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN
                        || study.getInstructor().equals(currentMember))) {

            previousAnnouncements =
                    announcementRepository.findPreviousLectureAnnouncements(studyId, AnnouncementType.STUDY, round);
        } else {
            // 일반 사용자라면 공개된 공지에서만 이전 공지 조회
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
            Long studyId, Long currentAnnouncementId, Member currentMember, Study study, Integer round) {
        Announcement currentAnnouncement =
                announcementRepository.findById(currentAnnouncementId).orElse(null);
        if (currentAnnouncement == null) return null;

        List<Announcement> nextAnnouncements;

        // 강사 또는 관리자라면 모든 공지에서 다음 공지 조회
        if (currentMember != null
                && (currentMember.getMemberRole() == MemberRole.ADMIN
                        || study.getInstructor().equals(currentMember))) {

            nextAnnouncements =
                    announcementRepository.findNextLectureAnnouncements(studyId, AnnouncementType.STUDY, round);
        } else {
            // 일반 사용자라면 공개된 공지에서만 다음 공지 조회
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
