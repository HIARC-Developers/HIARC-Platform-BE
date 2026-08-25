package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberStatusChangedEvent;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudyRequest;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link AdminStudyService} 가드절 단위 테스트.
 *
 * <p>스터디 생성/수정 시 날짜 유효성(스터디·모집 기간, 학기 포함 여부) 검증 위주. 학기는 2025-1학기(2025-03-01 ~ 2025-08-31)로 고정한다.
 */
@ExtendWith(MockitoExtension.class)
class AdminStudyServiceTest {

    private static final Long SEMESTER_ID = 1L;
    private static final Long STUDY_ID = 1L;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private SemesterMemberApprovalPublisher approvalPublisher;

    @InjectMocks
    private AdminStudyService adminStudyService;

    private Semester semester() {
        return Semester.createSemester(2025, SemesterType.FIRST); // 03-01 ~ 08-31
    }

    /** id 가 있는 학기 — {@code isCurrentSemester} 가 id 비교를 하므로 리플렉션 id 가 필요하다. */
    private Semester semesterWithId() {
        Semester semester = semester();
        ReflectionTestUtils.setField(semester, "id", SEMESTER_ID);
        return semester;
    }

    private CreateStudyRequest createRequest(
            LocalDate startDate, LocalDate endDate, LocalDate recruitStart, LocalDate recruitEnd) {
        return new CreateStudyRequest(
                "스터디",
                "handle",
                false,
                SEMESTER_ID,
                startDate,
                endDate,
                List.of(DayOfWeek.MONDAY),
                LocalTime.of(19, 0),
                false,
                "Java",
                "소개",
                recruitStart,
                recruitEnd,
                "주의",
                true);
    }

    @Nested
    @DisplayName("createStudy() 조회 가드")
    class CreateStudyLookup {

        @Test
        @DisplayName("학기가 없으면 SEMESTER_NOT_FOUND")
        void semesterNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminStudyService.createStudy(createRequest(
                            LocalDate.of(2025, 4, 1),
                            LocalDate.of(2025, 5, 1),
                            LocalDate.of(2025, 3, 10),
                            LocalDate.of(2025, 3, 20))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("강사(linearSolveHandle)가 없으면 MEMBER_NOT_FOUND")
        void instructorNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester()));
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminStudyService.createStudy(createRequest(
                            LocalDate.of(2025, 4, 1),
                            LocalDate.of(2025, 5, 1),
                            LocalDate.of(2025, 3, 10),
                            LocalDate.of(2025, 3, 20))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("createStudy() 날짜 검증")
    class CreateStudyDateValidation {

        private void stubSemesterAndInstructor() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester()));
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle"))
                    .thenReturn(Optional.of(MemberFixture.instructor(2L)));
        }

        @Test
        @DisplayName("스터디 시작일이 종료일 이후이면 STUDY_START_AFTER_END")
        void studyStartAfterEnd() {
            stubSemesterAndInstructor();

            assertThatThrownBy(() -> adminStudyService.createStudy(createRequest(
                            LocalDate.of(2025, 5, 1),
                            LocalDate.of(2025, 4, 1),
                            LocalDate.of(2025, 3, 10),
                            LocalDate.of(2025, 3, 20))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_START_AFTER_END);
        }

        @Test
        @DisplayName("모집 시작일이 모집 종료일 이후이면 STUDY_RECRUIT_START_AFTER_END")
        void recruitStartAfterEnd() {
            stubSemesterAndInstructor();

            assertThatThrownBy(() -> adminStudyService.createStudy(createRequest(
                            LocalDate.of(2025, 4, 1),
                            LocalDate.of(2025, 5, 1),
                            LocalDate.of(2025, 3, 20),
                            LocalDate.of(2025, 3, 10))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_RECRUIT_START_AFTER_END);
        }

        @Test
        @DisplayName("모집 종료일이 스터디 종료일 이후이면 STUDY_RECRUIT_END_AFTER_STUDY_END")
        void recruitEndAfterStudyEnd() {
            stubSemesterAndInstructor();

            assertThatThrownBy(() -> adminStudyService.createStudy(createRequest(
                            LocalDate.of(2025, 4, 1),
                            LocalDate.of(2025, 5, 1),
                            LocalDate.of(2025, 3, 1),
                            LocalDate.of(2025, 6, 1))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_RECRUIT_END_AFTER_STUDY_END);
        }

        @Test
        @DisplayName("스터디 기간이 학기 범위를 벗어나면 STUDY_NOT_IN_SEMESTER")
        void studyNotInSemester() {
            stubSemesterAndInstructor();

            // 스터디 시작이 학기 시작(2025-03-01)보다 이른 2025-02-01
            assertThatThrownBy(() -> adminStudyService.createStudy(createRequest(
                            LocalDate.of(2025, 2, 1),
                            LocalDate.of(2025, 5, 1),
                            LocalDate.of(2025, 1, 15),
                            LocalDate.of(2025, 1, 20))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_IN_SEMESTER);
        }

        @Test
        @DisplayName("유효한 요청이면 스터디를 저장한다")
        void validRequest_saves() {
            Semester semester = semester();
            Member instructor = MemberFixture.instructor(2L);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.of(instructor));
            when(semesterMemberRepository.findBySemesterAndMember(semester, instructor))
                    .thenReturn(Optional.of(SemesterMember.createApprovedSemesterMember(semester, instructor)));

            adminStudyService.createStudy(createRequest(
                    LocalDate.of(2025, 4, 1),
                    LocalDate.of(2025, 5, 1),
                    LocalDate.of(2025, 3, 10),
                    LocalDate.of(2025, 3, 20)));

            verify(studyRepository).save(any(Study.class));
        }

        @Test
        @DisplayName("현재 학기 스터디장은 SemesterMember 생성 후 등급 파생 이벤트를 발행한다")
        void newInstructorSemesterMember_currentSemester_publishes() {
            Semester semester = semesterWithId();
            Member instructor = MemberFixture.instructor(2L);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.of(instructor));
            when(semesterMemberRepository.findBySemesterAndMember(semester, instructor))
                    .thenReturn(Optional.empty());
            when(semesterMemberRepository.save(any(SemesterMember.class))).thenAnswer(invocation -> {
                SemesterMember saved = invocation.getArgument(0, SemesterMember.class);
                ReflectionTestUtils.setField(saved, "id", 9L);
                return saved;
            });
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));

            adminStudyService.createStudy(createRequest(
                    LocalDate.of(2025, 4, 1),
                    LocalDate.of(2025, 5, 1),
                    LocalDate.of(2025, 3, 10),
                    LocalDate.of(2025, 3, 20)));

            verify(eventPublisher)
                    .publishEvent(new SemesterMemberStatusChangedEvent(9L, 2L, ApplicationStatus.APPROVED));
            verify(approvalPublisher).publishIfApproved(any(SemesterMember.class));
        }

        @Test
        @DisplayName("현재 학기가 아니어도 스터디장 승인 이벤트는 발행한다 — 팀 소속은 학기와 무관하다")
        void newInstructorSemesterMember_notCurrentSemester_publishesApproval() {
            Semester semester = semesterWithId();
            Member instructor = MemberFixture.instructor(2L);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.of(instructor));
            when(semesterMemberRepository.findBySemesterAndMember(semester, instructor))
                    .thenReturn(Optional.empty());
            when(semesterMemberRepository.save(any(SemesterMember.class))).thenAnswer(invocation -> {
                SemesterMember saved = invocation.getArgument(0, SemesterMember.class);
                ReflectionTestUtils.setField(saved, "id", 9L);
                return saved;
            });
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            adminStudyService.createStudy(createRequest(
                    LocalDate.of(2025, 4, 1),
                    LocalDate.of(2025, 5, 1),
                    LocalDate.of(2025, 3, 10),
                    LocalDate.of(2025, 3, 20)));

            ArgumentCaptor<SemesterMember> captor = ArgumentCaptor.forClass(SemesterMember.class);
            verify(approvalPublisher).publishIfApproved(captor.capture());
            assertThat(captor.getValue().getId()).isEqualTo(9L);
            assertThat(captor.getValue().getApplicationStatus()).isEqualTo(ApplicationStatus.APPROVED);
        }

        @Test
        @DisplayName("현재 학기가 아니면 스터디장 등급 파생 이벤트를 발행하지 않는다")
        void newInstructorSemesterMember_notCurrentSemester_doesNotPublish() {
            Semester semester = semesterWithId();
            Member instructor = MemberFixture.instructor(2L);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.of(instructor));
            when(semesterMemberRepository.findBySemesterAndMember(semester, instructor))
                    .thenReturn(Optional.empty());
            when(semesterMemberRepository.save(any(SemesterMember.class))).thenAnswer(invocation -> {
                SemesterMember saved = invocation.getArgument(0, SemesterMember.class);
                ReflectionTestUtils.setField(saved, "id", 9L);
                return saved;
            });
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            adminStudyService.createStudy(createRequest(
                    LocalDate.of(2025, 4, 1),
                    LocalDate.of(2025, 5, 1),
                    LocalDate.of(2025, 3, 10),
                    LocalDate.of(2025, 3, 20)));

            verify(studyRepository).save(any(Study.class));
            // 등급 파생 이벤트만 막히면 된다. createStudy 는 LinearSolve 프로비저닝 이벤트를 학기와 무관하게 발행하므로
            // publishEvent 전체를 never() 로 막으면 그 발행까지 잡힌다 — 검증 대상을 이벤트 타입으로 좁힌다.
            verify(eventPublisher, never()).publishEvent(any(SemesterMemberStatusChangedEvent.class));
        }
    }

    @Nested
    @DisplayName("단순 조회 가드")
    class SimpleGuards {

        @Test
        @DisplayName("validateInstructorHandle - 없는 handle이면 MEMBER_NOT_FOUND")
        void validateInstructorHandle_notFound() {
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminStudyService.validateInstructorHandle(new HandleValidationRequest("handle")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("getStudyInfo - 스터디가 없으면 STUDY_NOT_FOUND")
        void getStudyInfo_notFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminStudyService.getStudyInfo(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("updateStudyByAdmin - 스터디가 없으면 STUDY_NOT_FOUND")
        void updateStudyByAdmin_notFound() {
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminStudyService.updateStudyByAdmin(
                            STUDY_ID,
                            new UpdateStudyRequest(null, null, null, null, null, null, null, null, null, null, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_NOT_FOUND);
        }

        @Test
        @DisplayName("updateStudyByAdmin - 갱신 결과가 시작일>종료일이면 STUDY_START_AFTER_END")
        void updateStudyByAdmin_startAfterEnd() {
            Study study = StudyFixture.recruiting(); // 학기 2025-1학기
            when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));

            UpdateStudyRequest request = new UpdateStudyRequest(
                    LocalDate.of(2025, 5, 1),
                    LocalDate.of(2025, 4, 1),
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);

            assertThatThrownBy(() -> adminStudyService.updateStudyByAdmin(STUDY_ID, request))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDY_START_AFTER_END);
        }
    }
}
