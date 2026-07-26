package com.hiarc.hiarc.domain.recruitment.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitingMemberUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentCreateRequest;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.RecruitmentUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link AdminRecruitmentService} 가드절 단위 테스트.
 */
@ExtendWith(MockitoExtension.class)
class AdminRecruitmentServiceTest {

    private static final Long SEMESTER_ID = 1L;
    private static final Long MEMBER_ID = 5L;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private RecruitmentUtil recruitmentUtil;

    @InjectMocks
    private AdminRecruitmentService adminRecruitmentService;

    @Nested
    @DisplayName("createRecruitment()")
    class CreateRecruitment {

        private final RecruitmentCreateRequest request = new RecruitmentCreateRequest(
                LocalDate.now().plusDays(1), LocalDate.now().plusDays(7));

        @Test
        @DisplayName("학기가 없으면 SEMESTER_NOT_FOUND")
        void semesterNotFound() {
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminRecruitmentService.createRecruitment(SEMESTER_ID, request))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("해당 학기가 이미 모집중이면 RECRUITMENT_ALREADY_IN_PROGRESS")
        void alreadyInProgress() {
            when(semesterRepository.findById(SEMESTER_ID))
                    .thenReturn(Optional.of(SemesterFixture.recruitingNow(SEMESTER_ID)));

            assertThatThrownBy(() -> adminRecruitmentService.createRecruitment(SEMESTER_ID, request))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_ALREADY_IN_PROGRESS);
        }

        @Test
        @DisplayName("다른 모집중 학기가 존재하면 RECRUITMENT_SEMESTER_EXISTS")
        void anotherRecruitingExists() {
            when(semesterRepository.findById(SEMESTER_ID))
                    .thenReturn(Optional.of(SemesterFixture.inProgress(SEMESTER_ID)));
            when(semesterQueryService.getCurrentRecruitingSemester())
                    .thenReturn(Optional.of(SemesterFixture.recruitingNow(2L)));

            assertThatThrownBy(() -> adminRecruitmentService.createRecruitment(SEMESTER_ID, request))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_SEMESTER_EXISTS);
        }
    }

    @Nested
    @DisplayName("updateRecruitingMember()")
    class UpdateRecruitingMember {

        private final Semester semester = SemesterFixture.inProgress(SEMESTER_ID);

        @Test
        @DisplayName("신청자가 없으면 RECRUITMENT_APPLICANT_NOT_FOUND")
        void applicantNotFound() {
            Member member = MemberFixture.regular(MEMBER_ID);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberRepository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminRecruitmentService.updateRecruitingMember(
                            SEMESTER_ID, MEMBER_ID, new RecruitingMemberUpdateRequest(ApplicationStatus.APPROVED)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_APPLICANT_NOT_FOUND);
        }

        @Test
        @DisplayName("운영진의 상태를 변경하려 하면 ADMIN_STATUS_CHANGE_ERROR")
        void adminStatusChange() {
            Member member = MemberFixture.regular(MEMBER_ID);
            SemesterMember admin = SemesterMember.createAdminSemesterMember(semester, member, AdminRole.PRESIDENT);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberRepository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(admin));

            assertThatThrownBy(() -> adminRecruitmentService.updateRecruitingMember(
                            SEMESTER_ID, MEMBER_ID, new RecruitingMemberUpdateRequest(ApplicationStatus.REJECTED)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.ADMIN_STATUS_CHANGE_ERROR);
        }

        @Test
        @DisplayName("동일한 상태로 변경하려 하면 DUPLICATED_STATUS_CHANGE")
        void duplicatedStatus() {
            Member member = MemberFixture.regular(MEMBER_ID);
            SemesterMember approved =
                    SemesterMember.createApprovedSemesterMember(semester, member); // APPROVED, adminRole NONE
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberRepository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberRepository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(approved));

            assertThatThrownBy(() -> adminRecruitmentService.updateRecruitingMember(
                            SEMESTER_ID, MEMBER_ID, new RecruitingMemberUpdateRequest(ApplicationStatus.APPROVED)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.DUPLICATED_STATUS_CHANGE);
        }
    }
}
