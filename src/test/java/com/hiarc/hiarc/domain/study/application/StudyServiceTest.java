package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.Recruitment;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.common.vo.time.TimeRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.dao.StudyAnnouncementRepository;
import com.hiarc.hiarc.domain.study.dao.StudyMemberRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyAnnouncement;
import com.hiarc.hiarc.domain.study.domain.StudyMember;
import com.hiarc.hiarc.domain.study.domain.StudyRole;
import com.hiarc.hiarc.domain.study.domain.vo.Assignment;
import com.hiarc.hiarc.domain.study.domain.vo.Attendance;
import com.hiarc.hiarc.domain.study.dto.request.AssignMentorRequest;
import com.hiarc.hiarc.domain.study.dto.request.CheckAttendanceRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyNoticeRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.AttendanceStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.HomeworkStatusResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyMemberListResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.NotFoundException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StudyServiceTest {

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudyMemberRepository studyMemberRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private StudyAnnouncementRepository studyAnnouncementRepository;

    @InjectMocks
    private StudyService studyService;

    @Test
    @DisplayName("스터디 생성")
    void createStudy() {
        // given
        CreateStudyRequest request = CreateStudyRequest.builder()
                .name("Test Study")
                .introduction("Test Introduction")
                .totalRound(10)
                .dateRange(new DateRange(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 3, 31)))
                .timeRange(new TimeRange(LocalTime.of(10, 0), LocalTime.of(12, 0)))
                .dayOfWeek(DayOfWeek.MONDAY)
                .recruitment(null)
                .semesterId(1L)
                .build();

        // Mocking SemesterRepository
        Semester mockSemester =
                Semester.builder().id(1L).semesterYear(2024).semesterType(null).build();
        when(semesterRepository.findById(1L)).thenReturn(Optional.of(mockSemester));

        // when
        studyService.createStudy(request);

        // then
        verify(studyRepository).save(any());
    }

    @Test
    @DisplayName("모든 스터디 조회")
    void getAllStudies() {
        // given
        Study study1 = mock(Study.class);
        when(study1.getId()).thenReturn(1L);
        when(study1.getName()).thenReturn("Study 1");

        Study study2 = mock(Study.class);
        when(study2.getId()).thenReturn(2L);
        when(study2.getName()).thenReturn("Study 2");

        List<Study> studies = Arrays.asList(study1, study2);

        Member instructor1 = mock(Member.class);
        when(instructor1.getName()).thenReturn("Instructor 1");

        StudyMember studyMember1 = mock(StudyMember.class);
        when(studyMember1.getMember()).thenReturn(instructor1);

        when(studyRepository.findAll()).thenReturn(studies);
        when(studyMemberRepository.findByStudyAndStudyRole(study1, StudyRole.INSTRUCTOR))
                .thenReturn(Optional.of(studyMember1));
        when(studyMemberRepository.findByStudyAndStudyRole(study2, StudyRole.INSTRUCTOR))
                .thenReturn(Optional.empty());

        // when
        List<AllStudyResponse> result = studyService.getAllStudies();

        // then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getName()).isEqualTo("Study 1");
        assertThat(result.get(0).getInstructor()).isEqualTo("Instructor 1");
        assertThat(result.get(1).getName()).isEqualTo("Study 2");
        assertThat(result.get(1).getInstructor()).isEqualTo("N/A");
    }

    @Test
    @DisplayName("멘토 할당 - 성공")
    void assignMentor_success() {
        // given
        Long studyId = 1L;
        Long memberId = 1L;
        AssignMentorRequest request =
                AssignMentorRequest.builder().memberId(memberId).build();

        Study mockStudy = mock(Study.class);
        Member mockMember = mock(Member.class);

        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));
        when(memberRepository.findById(memberId)).thenReturn(Optional.of(mockMember));

        // when
        studyService.assignMentor(studyId, request);

        // then
        verify(studyMemberRepository).save(any(StudyMember.class));
    }

    @Test
    @DisplayName("멘토 할당 - 스터디를 찾을 수 없음")
    void assignMentor_studyNotFound() {
        // given
        Long studyId = 1L;
        Long memberId = 1L;
        AssignMentorRequest request =
                AssignMentorRequest.builder().memberId(memberId).build();

        when(studyRepository.findById(studyId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.assignMentor(studyId, request))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("멘토 할당 - 멤버를 찾을 수 없음")
    void assignMentor_memberNotFound() {
        // given
        Long studyId = 1L;
        Long memberId = 1L;
        AssignMentorRequest request =
                AssignMentorRequest.builder().memberId(memberId).build();

        Study mockStudy = mock(Study.class);

        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));
        when(memberRepository.findById(memberId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.assignMentor(studyId, request))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.MEMBER_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("스터디 공개 상태 설정 - 성공")
    void setStudyVisible_success() {
        // given
        Long studyId = 1L;
        Study mockStudy = mock(Study.class);
        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));

        // when
        studyService.setStudyVisible(studyId);

        // then
        verify(mockStudy).setStudyStatus(ActiveStatus.PRE_OPEN);
    }

    @Test
    @DisplayName("스터디 공개 상태 설정 - 스터디를 찾을 수 없음")
    void setStudyVisible_studyNotFound() {
        // given
        Long studyId = 1L;
        when(studyRepository.findById(studyId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.setStudyVisible(studyId))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("스터디 멤버 조회 - 성공")
    void getStudyMembers_success() {
        // given
        Long studyId = 1L;
        Study mockStudy = mock(Study.class);
        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));

        Member member1 = mock(Member.class);
        Member member2 = mock(Member.class);
        StudyMember studyMember1 = mock(StudyMember.class);
        StudyMember studyMember2 = mock(StudyMember.class);

        when(studyMember1.getMember()).thenReturn(member1);
        when(studyMember2.getMember()).thenReturn(member2);

        List<StudyMember> studyMembers = Arrays.asList(studyMember1, studyMember2);
        when(studyMemberRepository.findAllByStudy(mockStudy)).thenReturn(studyMembers);

        // when
        List<StudyMemberListResponse> result = studyService.getStudyMembers(studyId);

        // then
        assertThat(result).hasSize(2);
        verify(studyMember1).getMember();
        verify(studyMember2).getMember();
    }

    @Test
    @DisplayName("스터디 멤버 조회 - 스터디를 찾을 수 없음")
    void getStudyMembers_studyNotFound() {
        // given
        Long studyId = 1L;
        when(studyRepository.findById(studyId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.getStudyMembers(studyId))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("스터디 멤버 모집 시작 - 성공")
    void recruitStudyMembers_success() {
        // given
        Long studyId = 1L;
        Study mockStudy = mock(Study.class);
        Recruitment mockRecruitment = mock(Recruitment.class);

        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));
        when(mockStudy.getRecruitment()).thenReturn(mockRecruitment);

        // when
        studyService.recruitStudyMembers(studyId);

        // then
        verify(mockRecruitment).setRecruiting(true);
    }

    @Test
    @DisplayName("스터디 멤버 모집 시작 - 스터디를 찾을 수 없음")
    void recruitStudyMembers_studyNotFound() {
        // given
        Long studyId = 1L;
        when(studyRepository.findById(studyId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.recruitStudyMembers(studyId))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("스터디 공지 생성 - 성공")
    void createStudyNotice_success() {
        // given
        Long studyId = 1L;
        CreateStudyNoticeRequest request = CreateStudyNoticeRequest.builder()
                .title("Test Notice")
                .content("Test Content")
                .build();
        Study mockStudy = mock(Study.class);

        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));

        // when
        studyService.createStudyNotice(studyId, request);

        // then
        verify(studyAnnouncementRepository).save(any(StudyAnnouncement.class));
    }

    @Test
    @DisplayName("스터디 공지 생성 - 스터디를 찾을 수 없음")
    void createStudyNotice_studyNotFound() {
        // given
        Long studyId = 1L;
        CreateStudyNoticeRequest request = CreateStudyNoticeRequest.builder()
                .title("Test Notice")
                .content("Test Content")
                .build();
        when(studyRepository.findById(studyId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.createStudyNotice(studyId, request))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("출석 현황 조회 - 성공")
    void getAttendanceStatus_success() {
        // given
        Long studyId = 1L;
        Study mockStudy = mock(Study.class);
        when(mockStudy.getTotalRound()).thenReturn(10);
        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));

        Member member1 = mock(Member.class);
        Member member2 = mock(Member.class);
        StudyMember studyMember1 = mock(StudyMember.class);
        StudyMember studyMember2 = mock(StudyMember.class);
        Attendance attendance1 = mock(Attendance.class);
        Attendance attendance2 = mock(Attendance.class);

        when(studyMember1.getMember()).thenReturn(member1);
        when(studyMember2.getMember()).thenReturn(member2);
        when(studyMember1.getAttendance()).thenReturn(attendance1);
        when(studyMember2.getAttendance()).thenReturn(attendance2);
        when(attendance1.getPresentCount()).thenReturn(5);
        when(attendance2.getPresentCount()).thenReturn(8);

        List<StudyMember> studyMembers = Arrays.asList(studyMember1, studyMember2);
        when(studyMemberRepository.findAllByStudy(mockStudy)).thenReturn(studyMembers);

        // when
        List<AttendanceStatusResponse> result = studyService.getAttendanceStatus(studyId);

        // then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getPresentCount()).isEqualTo(5);
        assertThat(result.get(1).getPresentCount()).isEqualTo(8);
    }

    @Test
    @DisplayName("출석 현황 조회 - 스터디를 찾을 수 없음")
    void getAttendanceStatus_studyNotFound() {
        // given
        Long studyId = 1L;
        when(studyRepository.findById(studyId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.getAttendanceStatus(studyId))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("출석 체크 - 성공")
    void checkAttendance_success() {
        // given
        Long studyId = 1L;
        Long memberId = 1L;
        CheckAttendanceRequest request = CheckAttendanceRequest.builder()
                .memberId(memberId)
                .week(1)
                .status(true)
                .build();

        StudyMember mockStudyMember = mock(StudyMember.class);
        Attendance mockAttendance = mock(Attendance.class);

        when(studyMemberRepository.findByStudyIdAndMemberId(studyId, memberId))
                .thenReturn(Optional.of(mockStudyMember));
        when(mockStudyMember.getAttendance()).thenReturn(mockAttendance);

        // when
        studyService.checkAttendance(studyId, request);

        // then
        verify(mockAttendance).updateStatus(request.getWeek(), request.getStatus());
    }

    @Test
    @DisplayName("출석 체크 - 스터디 멤버를 찾을 수 없음")
    void checkAttendance_studyMemberNotFound() {
        // given
        Long studyId = 1L;
        Long memberId = 1L;
        CheckAttendanceRequest request = CheckAttendanceRequest.builder()
                .memberId(memberId)
                .week(1)
                .status(true)
                .build();

        when(studyMemberRepository.findByStudyIdAndMemberId(studyId, memberId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.checkAttendance(studyId, request))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_MEMBER_NOT_FOUND.getMessage());
    }

    @Test
    @DisplayName("과제 현황 조회 - 성공")
    void getHomeworkStatus_success() {
        // given
        Long studyId = 1L;
        Study mockStudy = mock(Study.class);
        when(mockStudy.getTotalRound()).thenReturn(10);
        when(studyRepository.findById(studyId)).thenReturn(Optional.of(mockStudy));

        Member member1 = mock(Member.class);
        Member member2 = mock(Member.class);
        StudyMember studyMember1 = mock(StudyMember.class);
        StudyMember studyMember2 = mock(StudyMember.class);
        Assignment assignment1 = mock(Assignment.class);
        Assignment assignment2 = mock(Assignment.class);

        when(studyMember1.getMember()).thenReturn(member1);
        when(studyMember2.getMember()).thenReturn(member2);
        when(studyMember1.getAssignment()).thenReturn(assignment1);
        when(studyMember2.getAssignment()).thenReturn(assignment2);
        when(assignment1.getCompletedCount()).thenReturn(5);
        when(assignment2.getCompletedCount()).thenReturn(8);

        List<StudyMember> studyMembers = Arrays.asList(studyMember1, studyMember2);
        when(studyMemberRepository.findAllByStudy(mockStudy)).thenReturn(studyMembers);

        // when
        List<HomeworkStatusResponse> result = studyService.getHomeworkStatus(studyId);

        // then
        assertThat(result).hasSize(2);
        assertThat(result.get(0).getCompletedCount()).isEqualTo(5);
        assertThat(result.get(1).getCompletedCount()).isEqualTo(8);
    }

    @Test
    @DisplayName("과제 현황 조회 - 스터디를 찾을 수 없음")
    void getHomeworkStatus_studyNotFound() {
        // given
        Long studyId = 1L;
        when(studyRepository.findById(studyId)).thenReturn(Optional.empty());

        // when & then
        assertThatThrownBy(() -> studyService.getHomeworkStatus(studyId))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining(ErrorStatus.STUDY_NOT_FOUND.getMessage());
    }
}
