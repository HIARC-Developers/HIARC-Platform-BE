package com.hiarc.hiarc.domain.recruitment.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitingMemberUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentCreateRequest;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
    private MemberV3Repository memberV3Repository;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private RecruitmentValidator recruitmentValidator;

    @Mock
    private SemesterMemberApprovalPublisher approvalPublisher;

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
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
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
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            SemesterMemberV3 admin = SemesterMemberV3.createAdminSemesterMember(semester, member, AdminRole.PRESIDENT);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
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
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            SemesterMemberV3 approved =
                    SemesterMemberV3.createApprovedSemesterMember(semester, member); // APPROVED, adminRole NONE
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(semester));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, member))
                    .thenReturn(Optional.of(approved));

            assertThatThrownBy(() -> adminRecruitmentService.updateRecruitingMember(
                            SEMESTER_ID, MEMBER_ID, new RecruitingMemberUpdateRequest(ApplicationStatus.APPROVED)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.DUPLICATED_STATUS_CHANGE);
        }
    }

    /**
     * 승인 이벤트 발행.
     *
     * <p>{@code updateRecruitingMember} 는 "모집중 학기인가 × 과거·미래·현재인가" 로 상태를 바꾸는 분기가 5개다. 그중 셋은 등급 파생을
     * 오염시키지 않으려고 일부러 {@code updateApplicationStatusOnly}(기존 이벤트 미발행) 를 탄다. 승인 이벤트는 학기 가드 없이 발행하는
     * 것이 결정이므로(SemesterMemberApprovalPublisher 클래스 주석) <b>그 셋에서도</b> 나가야 한다.
     */
    @Nested
    @DisplayName("updateRecruitingMember() — 승인 이벤트 발행")
    class PublishesApproval {

        private final RecruitingMemberUpdateRequest approve =
                new RecruitingMemberUpdateRequest(ApplicationStatus.APPROVED);

        /** 오늘이 속한 학기. 러너의 날짜에 기대지 않도록 항상 현재 시각에서 계산한다. */
        private Semester currentSemester() {
            LocalDate today = LocalDate.now();
            if (today.getMonthValue() >= 3 && today.getMonthValue() <= 8) {
                return semester(today.getYear(), SemesterType.FIRST);
            }
            return today.getMonthValue() >= 9
                    ? semester(today.getYear(), SemesterType.SECOND)
                    : semester(today.getYear() - 1, SemesterType.SECOND);
        }

        private Semester pastSemester() {
            return semester(LocalDate.now().getYear() - 2, SemesterType.FIRST);
        }

        private Semester futureSemester() {
            return semester(LocalDate.now().getYear() + 2, SemesterType.FIRST);
        }

        private Semester semester(int year, SemesterType type) {
            return Semester.createSemester(year, type);
        }

        /** 요청 학기의 신청자를 PENDING 으로 세팅하고 {@code currentRecruiting} 을 모집중 학기로 물린다. */
        private void givenApplicant(Semester target, Semester currentRecruiting) {
            MemberV3 member = MemberFixture.regular(MEMBER_ID);
            SemesterMemberV3 applicant = SemesterMemberV3.createPendingSemesterMember(target, member);
            when(semesterRepository.findById(SEMESTER_ID)).thenReturn(Optional.of(target));
            when(memberV3Repository.findById(MEMBER_ID)).thenReturn(Optional.of(member));
            when(semesterMemberV3Repository.findBySemesterAndMember(target, member))
                    .thenReturn(Optional.of(applicant));
            when(semesterQueryService.getCurrentRecruitingSemester())
                    .thenReturn(Optional.ofNullable(currentRecruiting));
        }

        private void assertPublishedWith(ApplicationStatus expected) {
            ArgumentCaptor<SemesterMemberV3> captor = ArgumentCaptor.forClass(SemesterMemberV3.class);
            verify(approvalPublisher).publishIfApproved(captor.capture());
            assertThat(captor.getValue().getApplicationStatus()).isEqualTo(expected);
        }

        @Test
        @DisplayName("모집중 학기 = 현재 학기 승인 → 발행")
        void currentRecruitingCurrentSemester() {
            Semester target = currentSemester();
            givenApplicant(target, target);

            adminRecruitmentService.updateRecruitingMember(SEMESTER_ID, MEMBER_ID, approve);

            assertPublishedWith(ApplicationStatus.APPROVED);
        }

        @Test
        @DisplayName("모집중 학기 = 미래 학기 승인 → 기존 이벤트는 미발행이지만 승인 이벤트는 발행")
        void currentRecruitingFutureSemester() {
            Semester target = futureSemester();
            givenApplicant(target, target);

            adminRecruitmentService.updateRecruitingMember(SEMESTER_ID, MEMBER_ID, approve);

            assertPublishedWith(ApplicationStatus.APPROVED);
        }

        @Test
        @DisplayName("모집중이 아닌 과거 학기 승인 → 발행 (학기 가드 없음)")
        void nonRecruitingPastSemester() {
            givenApplicant(pastSemester(), currentSemester());

            adminRecruitmentService.updateRecruitingMember(SEMESTER_ID, MEMBER_ID, approve);

            assertPublishedWith(ApplicationStatus.APPROVED);
        }

        @Test
        @DisplayName("모집중이 아닌 미래 학기 승인 → 발행 (학기 가드 없음)")
        void nonRecruitingFutureSemester() {
            givenApplicant(futureSemester(), currentSemester());

            adminRecruitmentService.updateRecruitingMember(SEMESTER_ID, MEMBER_ID, approve);

            assertPublishedWith(ApplicationStatus.APPROVED);
        }

        @Test
        @DisplayName("모집중 학기가 없을 때 현재 학기 승인 → 발행")
        void noRecruitingSemester() {
            givenApplicant(currentSemester(), null);

            adminRecruitmentService.updateRecruitingMember(SEMESTER_ID, MEMBER_ID, approve);

            assertPublishedWith(ApplicationStatus.APPROVED);
        }

        @Test
        @DisplayName("REJECTED 로의 변경은 APPROVED 가 아니므로 발행 판정에서 걸러진다")
        void rejectedIsNotApproved() {
            Semester target = currentSemester();
            givenApplicant(target, target);

            adminRecruitmentService.updateRecruitingMember(
                    SEMESTER_ID, MEMBER_ID, new RecruitingMemberUpdateRequest(ApplicationStatus.REJECTED));

            assertPublishedWith(ApplicationStatus.REJECTED);
        }
    }
}
