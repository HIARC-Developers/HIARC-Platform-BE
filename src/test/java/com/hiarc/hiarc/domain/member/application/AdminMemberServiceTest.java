package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.dto.request.AdminCreateRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminDeleteRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminUpdateRequest;
import com.hiarc.hiarc.domain.member.dto.response.InstructorListResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberAdminRoleChangedEvent;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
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
 * {@link AdminMemberService} 단위 테스트.
 *
 * <p>가드절 + 운영진 직책 변경의 이벤트 발행 계약을 검증한다. 등급 파생은 이 서비스가 아니라 {@code SemesterEventHandler}가 {@code
 * MemberRolePolicy}로 수행하므로, 여기서는 <b>Member를 직접 변이하지 않고 이벤트만 발행</b>하는지를 고정한다.
 */
@ExtendWith(MockitoExtension.class)
class AdminMemberServiceTest {

    private static final Long SEMESTER_ID = 1L;
    private static final Long MEMBER_ID = 5L;
    private static final Long SEMESTER_MEMBER_ID = 7L;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private MemberV3Repository memberV3Repository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private SemesterMemberApprovalPublisher approvalPublisher;

    @InjectMocks
    private AdminMemberService adminMemberService;

    private final Semester semester = Semester.createSemester(2026, SemesterType.FIRST);

    /** id 가 있는 현재 학기 — {@code isCurrentSemester} 가 id 비교를 하므로 리플렉션 id 가 필요하다. */
    private static Semester currentSemester() {
        return SemesterFixture.inProgress(SEMESTER_ID);
    }

    private static SemesterMemberV3 withId(SemesterMemberV3 semesterMember) {
        ReflectionTestUtils.setField(semesterMember, "id", SEMESTER_MEMBER_ID);
        return semesterMember;
    }

    private void expectAdminRoleChangedPublished() {
        verify(eventPublisher).publishEvent(new SemesterMemberAdminRoleChangedEvent(SEMESTER_MEMBER_ID, MEMBER_ID));
    }

    @Nested
    @DisplayName("withdrawMember()")
    class WithdrawMember {

        @Test
        @DisplayName("회원이 없으면 MEMBER_NOT_FOUND")
        void memberNotFound() {
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.withdrawMember(MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("학회원(REGULAR)이 아니면 MEMBER_NOT_REGULAR")
        void notRegular() {
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(MemberFixture.admin(MEMBER_ID)));

            assertThatThrownBy(() -> adminMemberService.withdrawMember(MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        @Test
        @DisplayName("학회원이면 준회원(ASSOCIATE)으로 전환한다")
        void regular_becomesAssociate() {
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));

            adminMemberService.withdrawMember(MEMBER_ID);

            assertThat(member.getMemberRole()).isEqualTo(MemberRole.ASSOCIATE);
        }
    }

    @Nested
    @DisplayName("createAdmin()")
    class CreateAdmin {

        private AdminCreateRequest request(Long semesterId, AdminRole role) {
            return new AdminCreateRequest(semesterId, "handle", role);
        }

        @Test
        @DisplayName("지정 학기가 없으면 SEMESTER_NOT_FOUND")
        void semesterNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("학기 미지정이고 현재 학기도 없으면 CURRENT_SEMESTER_NOT_FOUND")
        void noCurrentSemester() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(null, AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.CURRENT_SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("회원이 없으면 MEMBER_NOT_FOUND")
        void memberNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("adminRole이 NONE이면 BAD_REQUEST")
        void noneRole() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findByHandleIgnoreCase("handle"))
                    .thenReturn(Optional.of(MemberFixture.regular(MEMBER_ID)));

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.NONE)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("이미 관리자면 ADMIN_ALREADY_EXISTS")
        void alreadyAdmin() {
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            SemesterMemberV3 existing =
                    SemesterMemberV3.createAdminSemesterMember(semester, member, AdminRole.PRESIDENT);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(existing));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty()); // isCurrentSemester=false

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ADMIN_ALREADY_EXISTS);
        }

        @Test
        @DisplayName("현재 학기 + 기존 SemesterMember면 승인·직책만 기록하고 Member는 직접 변이하지 않는다")
        void currentSemester_existingSemesterMember_publishesInsteadOfMutatingMember() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.associate(MEMBER_ID);
            SemesterMemberV3 existing = withId(SemesterMemberV3.createPendingSemesterMember(current, member));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(current));
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(current, member))
                    .thenReturn(Optional.of(existing));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));

            adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.PRESIDENT));

            assertThat(existing.getApplicationStatus()).isEqualTo(ApplicationStatus.APPROVED);
            assertThat(existing.getAdminRole()).isEqualTo(AdminRole.PRESIDENT);
            // 등급 파생은 핸들러 몫 — 이 트랜잭션에서 Member는 변하지 않는다
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.ASSOCIATE);
            assertThat(member.getAdminRole()).isEqualTo(AdminRole.NONE);
            expectAdminRoleChangedPublished();
        }

        @Test
        @DisplayName("현재 학기 + SemesterMemberV3 미존재면 새로 저장하고 저장된 id로 이벤트를 발행한다")
        void currentSemester_newSemesterMember_savesAndPublishes() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.associate(MEMBER_ID);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(current));
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(current, member))
                    .thenReturn(Optional.empty());
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));
            when(semesterMemberV3Repository.save(any(SemesterMemberV3.class)))
                    .thenAnswer(invocation -> withId(invocation.getArgument(0, SemesterMemberV3.class)));

            adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.SECRETARY));

            assertThat(member.getMemberRole()).isEqualTo(MemberRole.ASSOCIATE);
            expectAdminRoleChangedPublished();
        }

        @Test
        @DisplayName("현재 학기가 아니면 이벤트를 발행하지 않는다 (등급은 현재 학기 기록에서만 파생)")
        void notCurrentSemester_doesNotPublish() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.associate(MEMBER_ID);
            SemesterMemberV3 existing = withId(SemesterMemberV3.createPendingSemesterMember(current, member));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(current));
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(current, member))
                    .thenReturn(Optional.of(existing));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.PRESIDENT));

            assertThat(existing.getAdminRole()).isEqualTo(AdminRole.PRESIDENT);
            verify(eventPublisher, never()).publishEvent(any(Object.class));
        }
    }

    @Nested
    @DisplayName("updateAdmin()")
    class UpdateAdmin {

        private AdminUpdateRequest request(AdminRole role) {
            return new AdminUpdateRequest(SEMESTER_ID, role);
        }

        @Test
        @DisplayName("회원이 없으면 MEMBER_NOT_FOUND")
        void memberNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("adminRole이 NONE이면 MEMBER_INFO_INVALID")
        void noneRole() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(MemberFixture.regular(MEMBER_ID)));

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.NONE)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_INFO_INVALID);
        }

        @Test
        @DisplayName("해당 학기에 등록되지 않았으면 MEMBER_NOT_ENROLLED_IN_SEMESTER")
        void notEnrolled() {
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER);
        }

        @Test
        @DisplayName("관리자가 아닌 회원이면 ADMIN_NOT_FOUND")
        void notAdmin() {
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            SemesterMemberV3 approved =
                    SemesterMemberV3.createApprovedSemesterMember(semester, member); // adminRole=NONE
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(approved));

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ADMIN_NOT_FOUND);
        }

        @Test
        @DisplayName("현재 학기면 직책만 기록하고 MemberV3 갱신은 이벤트로 위임한다")
        void currentSemester_publishesInsteadOfMutatingMember() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.admin(MEMBER_ID); // ADMIN / PRESIDENT
            SemesterMemberV3 adminSemesterMember =
                    withId(SemesterMemberV3.createAdminSemesterMember(current, member, AdminRole.PRESIDENT));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(current));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(current, member))
                    .thenReturn(Optional.of(adminSemesterMember));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));

            adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.STAFF));

            assertThat(adminSemesterMember.getAdminRole()).isEqualTo(AdminRole.STAFF);
            assertThat(member.getAdminRole()).isEqualTo(AdminRole.PRESIDENT); // 아직 미반영 — 핸들러 몫
            expectAdminRoleChangedPublished();
        }
    }

    @Nested
    @DisplayName("deleteAdmin()")
    class DeleteAdmin {

        private final AdminDeleteRequest request = new AdminDeleteRequest(SEMESTER_ID);

        @Test
        @DisplayName("회원이 없으면 MEMBER_NOT_FOUND")
        void memberNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.deleteAdmin(MEMBER_ID, request))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("해당 학기에 등록되지 않았으면 MEMBER_NOT_ENROLLED_IN_SEMESTER")
        void notEnrolled() {
            MemberV3 member = MemberFixture.admin(MEMBER_ID);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.deleteAdmin(MEMBER_ID, request))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER);
        }

        @Test
        @DisplayName("관리자가 아니면 ADMIN_NOT_FOUND")
        void notAdmin() {
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            SemesterMemberV3 approved = SemesterMemberV3.createApprovedSemesterMember(semester, member);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(approved));

            assertThatThrownBy(() -> adminMemberService.deleteAdmin(MEMBER_ID, request))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ADMIN_NOT_FOUND);
        }

        @Test
        @DisplayName("현재 학기면 직책만 해제하고 등급 파생은 이벤트로 위임한다")
        void currentSemester_publishesInsteadOfMutatingMember() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.admin(MEMBER_ID);
            SemesterMemberV3 adminSemesterMember =
                    withId(SemesterMemberV3.createAdminSemesterMember(current, member, AdminRole.PRESIDENT));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(current));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(current, member))
                    .thenReturn(Optional.of(adminSemesterMember));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));

            adminMemberService.deleteAdmin(MEMBER_ID, request);

            assertThat(adminSemesterMember.getAdminRole()).isEqualTo(AdminRole.NONE);
            assertThat(adminSemesterMember.getAdminStartedAt()).isNull();
            // REGULAR 하드코딩 제거 — 등급은 핸들러가 MemberRolePolicy로 파생한다
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.ADMIN);
            expectAdminRoleChangedPublished();
        }

        @Test
        @DisplayName("현재 학기가 아니면 이벤트를 발행하지 않는다")
        void notCurrentSemester_doesNotPublish() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.admin(MEMBER_ID);
            SemesterMemberV3 adminSemesterMember =
                    withId(SemesterMemberV3.createAdminSemesterMember(current, member, AdminRole.PRESIDENT));
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(current));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(current, member))
                    .thenReturn(Optional.of(adminSemesterMember));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            adminMemberService.deleteAdmin(MEMBER_ID, request);

            assertThat(adminSemesterMember.getAdminRole()).isEqualTo(AdminRole.NONE);
            verify(eventPublisher, never()).publishEvent(any(Object.class));
        }
    }

    @Nested
    @DisplayName("getInstructorList() — 전환 전 강사")
    class GetInstructorList {

        @Test
        @DisplayName("전환 전 스터디는 구 강사 이름·핸들로 보여 주고 회원 번호는 null 이다")
        void legacyInstructorWithoutId() {
            Study current = StudyFixture.withInstructor(MemberFixture.regular(1_000_001L, "tourist"));
            ReflectionTestUtils.setField(current, "id", 1L);
            Study old = StudyFixture.withInstructor(null);
            ReflectionTestUtils.setField(old, "id", 2L);
            ReflectionTestUtils.setField(
                    old, "legacyInstructor", LegacyFixture.member(10L, "구강사", "old_handle", MemberRole.REGULAR));
            Study orphan = StudyFixture.withInstructor(null);
            ReflectionTestUtils.setField(orphan, "id", 3L);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(studyRepository.findBySemester(semester)).thenReturn(List.of(current, old, orphan));

            List<InstructorListResponse> result = adminMemberService.getInstructorList(SEMESTER_ID);

            assertThat(result)
                    .extracting(InstructorListResponse::studyId, InstructorListResponse::memberId)
                    .containsExactly(tuple(1L, 1_000_001L), tuple(2L, null));
            assertThat(result.get(1).handle()).isEqualTo("old_handle");
        }
    }

    @Nested
    @DisplayName("validateAdminHandle()")
    class ValidateAdminHandle {

        @Test
        @DisplayName("handle에 해당하는 회원이 없으면 MEMBER_NOT_FOUND")
        void notFound() {
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.validateAdminHandle(new HandleValidationRequest("handle")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }
    }

    /**
     * 운영진 임명은 곧 학회원 승인이다 — {@code createAdmin} 의 4개 지점 모두에서 승인 이벤트가 나가야 한다.
     *
     * <p>기존 {@code SemesterMemberAdminRoleChangedEvent} 와 달리 <b>현재 학기가 아니어도</b> 발행된다: 승인 이벤트는 등급이 아니라 승인
     * 사실을 알리므로 학기 가드를 두지 않는다(SemesterMemberApprovalPublisher 클래스 주석).
     */
    @Nested
    @DisplayName("createAdmin() — 승인 이벤트 발행")
    class CreateAdminPublishesApproval {

        private AdminCreateRequest request() {
            return new AdminCreateRequest(SEMESTER_ID, "handle", AdminRole.STAFF);
        }

        private void givenMember(Semester target, MemberV3 member, SemesterMemberV3 existing, Semester current) {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(target));
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(target, member))
                    .thenReturn(Optional.ofNullable(existing));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.ofNullable(current));
            if (existing == null) {
                when(semesterMemberV3Repository.save(any(SemesterMemberV3.class)))
                        .thenAnswer(invocation -> withId(invocation.getArgument(0, SemesterMemberV3.class)));
            }
        }

        private void assertApprovalPublished() {
            ArgumentCaptor<SemesterMemberV3> captor = ArgumentCaptor.forClass(SemesterMemberV3.class);
            verify(approvalPublisher).publishIfApproved(captor.capture());
            assertThat(captor.getValue().getApplicationStatus()).isEqualTo(ApplicationStatus.APPROVED);
            // 신규 생성 경로는 save 반환값을 넘겨야 id 가 non-null 이다
            assertThat(captor.getValue().getId()).isNotNull();
        }

        @Test
        @DisplayName("현재 학기 + 기존 SemesterMemberV3 → 발행")
        void currentSemesterExisting() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.associate(MEMBER_ID);
            givenMember(
                    current, member, withId(SemesterMemberV3.createPendingSemesterMember(current, member)), current);

            adminMemberService.createAdmin(request());

            assertApprovalPublished();
        }

        @Test
        @DisplayName("현재 학기 + 신규 생성 → 저장된 엔티티로 발행")
        void currentSemesterNew() {
            Semester current = currentSemester();
            MemberV3 member = MemberFixture.associate(MEMBER_ID);
            givenMember(current, member, null, current);

            adminMemberService.createAdmin(request());

            assertApprovalPublished();
        }

        @Test
        @DisplayName("현재 학기가 아님 + 기존 SemesterMemberV3 → 발행 (학기 가드 없음)")
        void otherSemesterExisting() {
            Semester target = SemesterFixture.closed(2L);
            MemberV3 member = MemberFixture.associate(MEMBER_ID);
            givenMember(target, member, withId(SemesterMemberV3.createPendingSemesterMember(target, member)), null);

            adminMemberService.createAdmin(request());

            assertApprovalPublished();
        }

        @Test
        @DisplayName("현재 학기가 아님 + 신규 생성 → 저장된 엔티티로 발행 (학기 가드 없음)")
        void otherSemesterNew() {
            Semester target = SemesterFixture.closed(2L);
            MemberV3 member = MemberFixture.associate(MEMBER_ID);
            givenMember(target, member, null, null);

            adminMemberService.createAdmin(request());

            assertApprovalPublished();
        }
    }
}
