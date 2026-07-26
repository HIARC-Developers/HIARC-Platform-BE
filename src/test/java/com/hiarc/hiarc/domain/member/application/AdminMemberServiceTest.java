package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.AdminCreateRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminUpdateRequest;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link AdminMemberService} 가드절 단위 테스트.
 *
 * <p>회원 탈퇴·관리자 생성/수정 시 회원·학기·권한 관련 가드를 검증한다.
 */
@ExtendWith(MockitoExtension.class)
class AdminMemberServiceTest {

    private static final Long SEMESTER_ID = 1L;
    private static final Long MEMBER_ID = 5L;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @InjectMocks
    private AdminMemberService adminMemberService;

    private final Semester semester = Semester.createSemester(2026, SemesterType.FIRST);

    @Nested
    @DisplayName("withdrawMember()")
    class WithdrawMember {

        @Test
        @DisplayName("회원이 없으면 MEMBER_NOT_FOUND")
        void memberNotFound() {
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.withdrawMember(MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("학회원(REGULAR)이 아니면 ACCESS_DENIED")
        void notRegular() {
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(MemberFixture.admin(MEMBER_ID)));

            assertThatThrownBy(() -> adminMemberService.withdrawMember(MEMBER_ID))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ACCESS_DENIED);
        }

        @Test
        @DisplayName("학회원이면 준회원(ASSOCIATE)으로 전환한다")
        void regular_becomesAssociate() {
            Member member = MemberFixture.regular(MEMBER_ID);
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));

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
            when(memberRepository.findByBojHandle("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("adminRole이 NONE이면 BAD_REQUEST")
        void noneRole() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findByBojHandle("handle")).thenReturn(Optional.of(MemberFixture.regular(MEMBER_ID)));

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.NONE)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.BAD_REQUEST);
        }

        @Test
        @DisplayName("이미 관리자면 ADMIN_ALREADY_EXISTS")
        void alreadyAdmin() {
            Member member = MemberFixture.regular(MEMBER_ID);
            SemesterMember existing = SemesterMember.createAdminSemesterMember(semester, member, AdminRole.PRESIDENT);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findByBojHandle("handle")).thenReturn(Optional.of(member));
            when(semesterMemberRepository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(existing));
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty()); // isCurrentSemester=false

            assertThatThrownBy(() -> adminMemberService.createAdmin(request(SEMESTER_ID, AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ADMIN_ALREADY_EXISTS);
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
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("adminRole이 NONE이면 MEMBER_INFO_INVALID")
        void noneRole() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(MemberFixture.regular(MEMBER_ID)));

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.NONE)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_INFO_INVALID);
        }

        @Test
        @DisplayName("해당 학기에 등록되지 않았으면 MEMBER_NOT_ENROLLED_IN_SEMESTER")
        void notEnrolled() {
            Member member = MemberFixture.regular(MEMBER_ID);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberRepository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_ENROLLED_IN_SEMESTER);
        }

        @Test
        @DisplayName("관리자가 아닌 회원이면 ADMIN_NOT_FOUND")
        void notAdmin() {
            Member member = MemberFixture.regular(MEMBER_ID);
            SemesterMember approved = SemesterMember.createApprovedSemesterMember(semester, member); // adminRole=NONE
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberRepository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(approved));

            assertThatThrownBy(() -> adminMemberService.updateAdmin(MEMBER_ID, request(AdminRole.PRESIDENT)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ADMIN_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("validateAdminHandle()")
    class ValidateAdminHandle {

        @Test
        @DisplayName("handle에 해당하는 회원이 없으면 MEMBER_NOT_FOUND")
        void notFound() {
            when(memberRepository.findByBojHandle("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminMemberService.validateAdminHandle(new BojHandleValidationRequest("handle")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }
    }
}
