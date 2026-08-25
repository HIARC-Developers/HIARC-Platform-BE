package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRequestedEvent;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyGroupRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyGroup;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyRequest;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyResponse;
import com.hiarc.hiarc.global.linearsolve.dto.StudyGroupPayload;
import com.hiarc.hiarc.global.linearsolve.dto.StudyMemberPayload;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersResponse;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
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

/** {@link StudyProvisionService} 단위 테스트. LinearSolve 는 실제로 호출하지 않는다. */
@ExtendWith(MockitoExtension.class)
class StudyProvisionServiceTest {

    private static final Long STUDY_ID = 10L;
    private static final String LINEAR_SOLVE_STUDY_ID = "018f2c1e-0000-7000-8000-000000000001";

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private StudyGroupRepository studyGroupRepository;

    @Mock
    private LinearSolvePartnerService linearSolvePartnerService;

    @Mock
    private AnnouncementRepository announcementRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private StudyProvisionService studyProvisionService;

    private Member instructor;

    @BeforeEach
    void setUp() {
        instructor = MemberFixture.instructor(1L);
        ReflectionTestUtils.setField(instructor, "linearSolveHandle", "instructor_handle");
    }

    private Member memberWithHandle(Long id, String handle) {
        Member member = MemberFixture.regular(id, handle);
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    private Student student(Study study, Member member, StudyGroup group) {
        Student created = Student.createStudent(member, study);
        if (group != null) {
            created.updateStudentGroup(group);
        }
        return created;
    }

    private StudyGroup group(Study study, Long id, String name) {
        StudyGroup created = StudyGroup.createStudyGroup(name, study);
        ReflectionTestUtils.setField(created, "id", id);
        return created;
    }

    private void stubStudy(Study study) {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study));
    }

    private void stubRoster(Study study, List<Student> students, List<StudyGroup> groups) {
        when(studentRepository.findAllByStudy(study)).thenReturn(students);
        when(studyGroupRepository.findAllByStudyIdOrderById(STUDY_ID)).thenReturn(groups);
    }

    private void stubBackfill(List<Long> announcementIds) {
        when(announcementRepository.findPublicStudyAnnouncementIds(STUDY_ID)).thenReturn(announcementIds);
    }

    private static CreateStudyResponse createResponse(List<String> unknownHandles) {
        return new CreateStudyResponse(LINEAR_SOLVE_STUDY_ID, true, List.of(), unknownHandles, List.of());
    }

    private static SyncStudyMembersResponse syncResponse(List<String> unknownHandles, List<String> ambiguousHandles) {
        return new SyncStudyMembersResponse(List.of(), unknownHandles, ambiguousHandles);
    }

    @Nested
    @DisplayName("최초 프로비저닝")
    class FirstProvision {

        @Test
        @DisplayName("createStudy 를 한 번 호출하고 응답의 study_id 를 저장한다")
        void createsStudyAndStoresId() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            stubStudy(study);
            stubRoster(study, List.of(student(study, memberWithHandle(2L, "alice"), null)), List.of());
            when(linearSolvePartnerService.createStudy(any())).thenReturn(createResponse(List.of()));

            studyProvisionService.provision(STUDY_ID);

            ArgumentCaptor<CreateStudyRequest> captor = ArgumentCaptor.forClass(CreateStudyRequest.class);
            verify(linearSolvePartnerService).createStudy(captor.capture());
            CreateStudyRequest request = captor.getValue();
            assertThat(request.externalId()).isEqualTo(String.valueOf(STUDY_ID));
            assertThat(request.title()).isEqualTo(study.getName());
            assertThat(request.descriptionMd()).isEqualTo(study.getIntroduction());
            assertThat(request.groups()).hasSize(1);

            assertThat(study.getLinearSolveStudyId()).isEqualTo(LINEAR_SOLVE_STUDY_ID);
            assertThat(study.isProvisionedToLinearSolve()).isTrue();
            assertThat(study.getMembersSyncedAt()).isNotNull();
            verify(linearSolvePartnerService, never()).syncStudyMembers(any(), any());
        }

        @Test
        @DisplayName("조 편성이 그대로 요청에 실린다")
        void sendsAssembledGroups() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            StudyGroup groupA = group(study, 100L, "A조");
            stubStudy(study);
            stubRoster(
                    study,
                    List.of(
                            student(study, memberWithHandle(2L, "alice"), groupA),
                            student(study, memberWithHandle(3L, "bob"), null)),
                    List.of(groupA));
            when(linearSolvePartnerService.createStudy(any())).thenReturn(createResponse(List.of()));

            studyProvisionService.provision(STUDY_ID);

            ArgumentCaptor<CreateStudyRequest> captor = ArgumentCaptor.forClass(CreateStudyRequest.class);
            verify(linearSolvePartnerService).createStudy(captor.capture());
            List<StudyGroupPayload> groups = captor.getValue().groups();
            assertThat(groups).extracting(StudyGroupPayload::externalId).containsExactly("100", "study-10-unassigned");
            assertThat(groups.stream()
                            .flatMap(group -> group.members().stream())
                            .map(StudyMemberPayload::handle))
                    .containsExactlyInAnyOrder("alice", "bob");
        }
    }

    @Nested
    @DisplayName("재호출 — 명단 full-sync")
    class Resync {

        @Test
        @DisplayName("이미 프로비저닝된 스터디는 syncStudyMembers 를 호출한다")
        void syncsMembers() {
            Study study = StudyFixture.provisioned(STUDY_ID, instructor, LINEAR_SOLVE_STUDY_ID);
            stubStudy(study);
            stubRoster(study, List.of(student(study, memberWithHandle(2L, "alice"), null)), List.of());
            when(linearSolvePartnerService.syncStudyMembers(eq(LINEAR_SOLVE_STUDY_ID), any()))
                    .thenReturn(syncResponse(List.of(), List.of()));

            studyProvisionService.provision(STUDY_ID);

            ArgumentCaptor<SyncStudyMembersRequest> captor = ArgumentCaptor.forClass(SyncStudyMembersRequest.class);
            verify(linearSolvePartnerService).syncStudyMembers(eq(LINEAR_SOLVE_STUDY_ID), captor.capture());
            assertThat(captor.getValue().groups()).hasSize(1);
            verify(linearSolvePartnerService, never()).createStudy(any());
            assertThat(study.getMembersSyncedAt()).isNotNull();
        }

        @Test
        @DisplayName("우리 studyId 가 아니라 LinearSolve 가 준 study_id 를 경로에 쓴다")
        void usesLinearSolveStudyIdInPath() {
            Study study = StudyFixture.provisioned(STUDY_ID, instructor, LINEAR_SOLVE_STUDY_ID);
            stubStudy(study);
            stubRoster(study, List.of(), List.of());
            when(linearSolvePartnerService.syncStudyMembers(any(), any()))
                    .thenReturn(syncResponse(List.of(), List.of()));

            studyProvisionService.provision(STUDY_ID);

            verify(linearSolvePartnerService).syncStudyMembers(eq(LINEAR_SOLVE_STUDY_ID), any());
        }
    }

    @Nested
    @DisplayName("건너뛰는 경우")
    class Skipped {

        @Test
        @DisplayName("비공개 스터디는 LinearSolve 를 호출하지 않는다 (D28)")
        void privateStudyIsSkipped() {
            Study study = StudyFixture.preparing();
            ReflectionTestUtils.setField(study, "id", STUDY_ID);
            stubStudy(study);

            studyProvisionService.provision(STUDY_ID);

            verifyNoInteractions(linearSolvePartnerService);
            assertThat(study.isProvisionedToLinearSolve()).isFalse();
            assertThat(study.getMembersSyncedAt()).isNull();
        }

        @Test
        @DisplayName("비공개 스터디는 명단 조회조차 하지 않는다")
        void privateStudyDoesNotLoadRoster() {
            Study study = StudyFixture.preparing();
            ReflectionTestUtils.setField(study, "id", STUDY_ID);
            stubStudy(study);

            studyProvisionService.provision(STUDY_ID);

            verifyNoInteractions(studentRepository, studyGroupRepository);
        }

        @Test
        @DisplayName("스터디가 없으면 조용히 반환한다 — 삭제된 스터디의 이벤트가 무한 재시도되면 안 된다")
        void missingStudyIsSkipped() {
            when(studyRepository.findById(anyLong())).thenReturn(Optional.empty());

            studyProvisionService.provision(STUDY_ID);

            verifyNoInteractions(linearSolvePartnerService);
        }
    }

    @Nested
    @DisplayName("부분 실패는 실패가 아니다")
    class PartialFailure {

        @Test
        @DisplayName("unknownHandles 가 있어도 프로비저닝은 성공으로 처리한다")
        void unknownHandlesDoNotFailProvisioning() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            stubStudy(study);
            stubRoster(study, List.of(student(study, memberWithHandle(2L, "alice"), null)), List.of());
            when(linearSolvePartnerService.createStudy(any())).thenReturn(createResponse(List.of("ghost", "other")));

            studyProvisionService.provision(STUDY_ID);

            assertThat(study.getLinearSolveStudyId()).isEqualTo(LINEAR_SOLVE_STUDY_ID);
            assertThat(study.getMembersSyncedAt()).isNotNull();
        }

        @Test
        @DisplayName("ambiguousHandles(특정 불가 계정)가 있어도 명단 동기화는 성공으로 처리한다")
        void ambiguousHandlesDoNotFailSync() {
            Study study = StudyFixture.provisioned(STUDY_ID, instructor, LINEAR_SOLVE_STUDY_ID);
            stubStudy(study);
            stubRoster(study, List.of(student(study, memberWithHandle(2L, "alice"), null)), List.of());
            when(linearSolvePartnerService.syncStudyMembers(any(), any()))
                    .thenReturn(syncResponse(List.of(), List.of("other_team_member")));

            studyProvisionService.provision(STUDY_ID);

            assertThat(study.getMembersSyncedAt()).isNotNull();
        }

        @Test
        @DisplayName("응답의 핸들 목록이 null 이어도 NPE 가 나지 않는다 — 명세 공백이라 실제로 안 올 수 있다")
        void nullHandleListsAreSafe() {
            Study study = StudyFixture.provisioned(STUDY_ID, instructor, LINEAR_SOLVE_STUDY_ID);
            stubStudy(study);
            stubRoster(study, List.of(), List.of());
            when(linearSolvePartnerService.syncStudyMembers(any(), any())).thenReturn(syncResponse(null, null));

            studyProvisionService.provision(STUDY_ID);

            assertThat(study.getMembersSyncedAt()).isNotNull();
        }
    }

    @Nested
    @DisplayName("최초 프로비저닝 직후 밀린 공지 재동기화")
    class AnnouncementBackfill {

        @Test
        @DisplayName("최초 프로비저닝이면 그 스터디의 공개 공지마다 동기화 이벤트를 발행한다")
        void publishesSyncEventPerAnnouncement() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            stubStudy(study);
            stubRoster(study, List.of(), List.of());
            when(linearSolvePartnerService.createStudy(any())).thenReturn(createResponse(List.of()));
            stubBackfill(List.of(101L, 102L, 103L));

            studyProvisionService.provision(STUDY_ID);

            verify(eventPublisher).publishEvent(new AnnouncementSyncRequestedEvent(101L));
            verify(eventPublisher).publishEvent(new AnnouncementSyncRequestedEvent(102L));
            verify(eventPublisher).publishEvent(new AnnouncementSyncRequestedEvent(103L));
        }

        @Test
        @DisplayName("이미 프로비저닝된 스터디는 재동기화하지 않는다 — 공지는 자기 경로로 이미 올라가 있다")
        void alreadyProvisionedDoesNotBackfill() {
            Study study = StudyFixture.provisioned(STUDY_ID, instructor, LINEAR_SOLVE_STUDY_ID);
            stubStudy(study);
            stubRoster(study, List.of(), List.of());
            when(linearSolvePartnerService.syncStudyMembers(any(), any()))
                    .thenReturn(syncResponse(List.of(), List.of()));

            studyProvisionService.provision(STUDY_ID);

            verifyNoInteractions(announcementRepository, eventPublisher);
        }

        @Test
        @DisplayName("비공개 스터디는 재동기화 대상 조회조차 하지 않는다")
        void privateStudyDoesNotBackfill() {
            Study study = StudyFixture.preparing();
            ReflectionTestUtils.setField(study, "id", STUDY_ID);
            stubStudy(study);

            studyProvisionService.provision(STUDY_ID);

            verifyNoInteractions(announcementRepository, eventPublisher);
        }

        @Test
        @DisplayName("밀린 공지가 없으면 이벤트를 발행하지 않는다")
        void noAnnouncementsMeansNoEvents() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            stubStudy(study);
            stubRoster(study, List.of(), List.of());
            when(linearSolvePartnerService.createStudy(any())).thenReturn(createResponse(List.of()));
            stubBackfill(List.of());

            studyProvisionService.provision(STUDY_ID);

            verifyNoInteractions(eventPublisher);
        }
    }

    @Nested
    @DisplayName("재시도 정책")
    class RetryPolicy {

        @Test
        @DisplayName("레이트 리밋이면 예외를 던져 재시도에 맡긴다")
        void rateLimitedIsRethrown() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            stubStudy(study);
            stubRoster(study, List.of(), List.of());
            when(linearSolvePartnerService.createStudy(any()))
                    .thenThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RATE_LIMITED));

            assertThatThrownBy(() -> studyProvisionService.provision(STUDY_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.LINEARSOLVE_RATE_LIMITED);
        }

        @Test
        @DisplayName("스키마 불일치는 던지지 않는다 — 재시도해도 결과가 같아 무한 재제출만 남는다")
        void schemaMismatchIsNotRethrown() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            stubStudy(study);
            stubRoster(study, List.of(), List.of());
            when(linearSolvePartnerService.createStudy(any()))
                    .thenThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH));

            studyProvisionService.provision(STUDY_ID);

            // 실패했으므로 동기화 시각을 남기지 않는다 — 성공한 것처럼 보이면 안 된다
            assertThat(study.getMembersSyncedAt()).isNull();
        }
    }

    @Nested
    @DisplayName("멱등성")
    class Idempotency {

        @Test
        @DisplayName("두 번 돌려도 createStudy 는 한 번만 — 두 번째는 명단 동기화로 넘어간다")
        void secondRunSyncsInsteadOfCreating() {
            Study study = StudyFixture.publicWithId(STUDY_ID, instructor);
            stubStudy(study);
            stubRoster(study, List.of(student(study, memberWithHandle(2L, "alice"), null)), List.of());
            when(linearSolvePartnerService.createStudy(any())).thenReturn(createResponse(List.of()));
            when(linearSolvePartnerService.syncStudyMembers(any(), any()))
                    .thenReturn(syncResponse(List.of(), List.of()));

            studyProvisionService.provision(STUDY_ID);
            studyProvisionService.provision(STUDY_ID);

            verify(linearSolvePartnerService).createStudy(any());
            verify(linearSolvePartnerService).syncStudyMembers(eq(LINEAR_SOLVE_STUDY_ID), any());
        }
    }
}
