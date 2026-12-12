package com.hiarc.hiarc.domain.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.service.MemberRolePolicy;
import com.hiarc.hiarc.domain.semester.application.SemesterMemberApprovalPublisher;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import jakarta.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link AuthService} 가드절 단위 테스트.
 *
 * <p>signup 은 외부 채점 서비스를 호출하지 않는다 — 소속 검증은 홍익대 이메일 인증이 대신하며, 핸들은 OIDC 로그인 시점에 확정된다. 그래서 이 테스트에는
 * 외부 연동 목이 하나도 없다.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private JwtService jwtService;

    @Mock
    private CookieProvider cookieProvider;

    @Mock
    private MemberV3Repository memberV3Repository;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Mock
    private SignupDraftService signupDraftService;

    @Mock
    private SemesterMemberApprovalPublisher approvalPublisher;

    /** 순수 정책이므로 목킹하지 않고 실제 규칙을 주입한다 — 등급 파생이 정책과 일치하는지 함께 검증하기 위함. */
    @Spy
    private MemberRolePolicy memberRolePolicy = new MemberRolePolicy();

    @InjectMocks
    private AuthService authService;

    private final Semester recruitingSemester = Semester.createSemester(2026, SemesterType.FIRST);

    private SignupRequest signupRequest() {
        return signupRequest(AbsenceStatus.ENROLLED);
    }

    private SignupRequest signupRequest(AbsenceStatus absenceStatus) {
        return new SignupRequest(
                "이름",
                "010-1234-5678",
                "C123456",
                "컴퓨터공학과",
                false,
                Grade.FRESHMAN,
                absenceStatus,
                List.of(),
                null,
                List.of(),
                "알고리즘 공부");
    }

    @Nested
    @DisplayName("signup()")
    class Signup {

        @Test
        @DisplayName("모집중인 학기가 없으면 RECRUITMENT_SEMESTER_NOT_IN_PROGRESS")
        void noRecruitingSemester() {
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_SEMESTER_NOT_IN_PROGRESS);
        }

        @Test
        @DisplayName("로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void noMember() {
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(recruitingSemester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("이메일 인증을 마치지 않았으면 EMAIL_NOT_VERIFIED")
        void emailNotVerified() {
            MemberV3 currentMember = MemberFixture.guest(1L);
            ReflectionTestUtils.setField(currentMember, "emailVerifiedAt", null);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(recruitingSemester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(currentMember));

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.EMAIL_NOT_VERIFIED);
        }

        @Test
        @DisplayName("핸들은 요청이 아니라 로그인 시점 값이 그대로 유지된다")
        void keepsLoginHandle() {
            Semester semester = SemesterFixture.recruitingNow(1L);
            MemberV3 currentMember = MemberFixture.regular(1L, "login_handle");
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(semester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, currentMember))
                    .thenReturn(Optional.empty());
            when(memberV3Repository.findByStudentId("C123456")).thenReturn(Optional.empty());

            authService.signup(signupRequest());

            assertThat(currentMember.getHandle()).isEqualTo("login_handle");
        }

        @Test
        @DisplayName("이미 신청했으면 RECRUITMENT_ALREADY_APPLIED")
        void alreadyApplied() {
            MemberV3 currentMember = MemberFixture.regular(1L);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(recruitingSemester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberV3Repository.findBySemesterAndMember(recruitingSemester, currentMember))
                    .thenReturn(Optional.of(
                            SemesterMemberV3.createPendingSemesterMember(recruitingSemester, currentMember)));

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_ALREADY_APPLIED);
        }

        @Test
        @DisplayName("다른 회원이 동일 학번을 사용 중이면 STUDENTID_CONFLICT")
        void studentIdConflict() {
            MemberV3 currentMember = MemberFixture.regular(1L);
            MemberV3 otherMember = MemberFixture.regular(2L);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(recruitingSemester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberV3Repository.findBySemesterAndMember(recruitingSemester, currentMember))
                    .thenReturn(Optional.empty());
            when(memberV3Repository.findByStudentId("C123456")).thenReturn(Optional.of(otherMember));

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDENTID_CONFLICT);
        }

        @Test
        @DisplayName("군휴학은 자동 승인되며 등급은 MemberRolePolicy 결과(REGULAR)와 일치한다")
        void militaryLeave_autoApprovedAsRegular() {
            Semester semester = SemesterFixture.recruitingNow(1L);
            MemberV3 currentMember = MemberFixture.guest(1L);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(semester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, currentMember))
                    .thenReturn(Optional.empty());
            when(memberV3Repository.findByStudentId("C123456")).thenReturn(Optional.empty());

            authService.signup(signupRequest(AbsenceStatus.MILITARY_LEAVE));

            assertThat(currentMember.getMemberRole()).isEqualTo(MemberRole.REGULAR);
            assertThat(currentMember.getIsSignupCompleted()).isTrue();
            // 군휴학 자동 승인도 승인 이벤트를 발행한다
            ArgumentCaptor<SemesterMemberV3> captor = ArgumentCaptor.forClass(SemesterMemberV3.class);
            verify(approvalPublisher).publishIfApproved(captor.capture());
            assertThat(captor.getValue().getApplicationStatus()).isEqualTo(ApplicationStatus.APPROVED);
        }

        @Test
        @DisplayName("일반 지원자는 PENDING_APPROVAL로 남고 등급을 승격하지 않는다")
        void generalApplicant_staysUnpromoted() {
            Semester semester = SemesterFixture.recruitingNow(1L);
            MemberV3 currentMember = MemberFixture.guest(1L);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(semester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, currentMember))
                    .thenReturn(Optional.empty());
            when(memberV3Repository.findByStudentId("C123456")).thenReturn(Optional.empty());

            authService.signup(signupRequest());

            assertThat(currentMember.getMemberRole()).isEqualTo(MemberRole.GUEST);
            // PENDING_APPROVAL 이라 발행 판정 컴포넌트가 걸러낸다
            ArgumentCaptor<SemesterMemberV3> captor = ArgumentCaptor.forClass(SemesterMemberV3.class);
            verify(approvalPublisher).publishIfApproved(captor.capture());
            assertThat(captor.getValue().getApplicationStatus()).isEqualTo(ApplicationStatus.PENDING_APPROVAL);
        }

        @Test
        @DisplayName("가입이 확정되면 임시 저장된 폼을 지운다")
        void clearsSignupDraftOnSuccess() {
            Semester semester = SemesterFixture.recruitingNow(1L);
            MemberV3 currentMember = MemberFixture.guest(1L);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(semester));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberV3Repository.findBySemesterAndMember(semester, currentMember))
                    .thenReturn(Optional.empty());
            when(memberV3Repository.findByStudentId("C123456")).thenReturn(Optional.empty());

            authService.signup(signupRequest());

            verify(signupDraftService).clear(1L);
        }

        @Test
        @DisplayName("이전 학기 신청 이력이 있어도 신규 모집 학기에는 다시 신청할 수 있다")
        void allowsReapplyInNewSemester() {
            Semester previous = SemesterFixture.recruitingNow(1L);
            Semester current = SemesterFixture.recruitingNow(2L);
            MemberV3 returning = MemberFixture.guest(1L);
            // 이전 학기 신청 이력은 남아 있지만, 중복 검사는 '현재 모집 학기' 로만 스코프된다.
            SemesterMemberV3 previousApplication = SemesterMemberV3.createApprovedSemesterMember(previous, returning);
            assertThat(previousApplication).isNotNull();

            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(current));
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(returning));
            when(semesterMemberV3Repository.findBySemesterAndMember(current, returning))
                    .thenReturn(Optional.empty());
            when(memberV3Repository.findByStudentId("C123456")).thenReturn(Optional.of(returning));

            authService.signup(signupRequest());

            // 기존 MemberV3 행을 그대로 재사용하고, 새 학기 SemesterMemberV3 만 추가한다.
            verify(semesterMemberV3Repository).save(org.mockito.ArgumentMatchers.any(SemesterMemberV3.class));
            assertThat(returning.getIsSignupCompleted()).isTrue();
        }
    }

    @Nested
    @DisplayName("getMyInfo() 승인 알림 — 학기 스코프 없이 조회하고 표시 술어로 판정 (#181)")
    class GetMyInfo {

        private static final LocalDate TODAY = LocalDate.now();

        @Test
        @DisplayName("현재 학기(2026-1) 중 모집 학기(2026-2)에서 승인되면 그 학기 알림이 표시된다")
        void showsNotificationOfRecruitingSemester() {
            MemberV3 member = MemberFixture.regular(1L);
            Semester current = SemesterFixture.inProgress(1L, 2026, SemesterType.FIRST);
            Semester recruiting = SemesterFixture.recruitingNow(2L, 2026, SemesterType.SECOND);
            SemesterMemberV3 approved = SemesterMemberV3.createApprovedSemesterMember(recruiting, member);

            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));
            when(semesterMemberV3Repository.findByMemberAndHasApprovedNotificationTrue(member))
                    .thenReturn(List.of(approved));

            var myInfo = authService.getMyInfo();

            assertThat(myInfo.approvedNotification()).isNotNull();
            assertThat(myInfo.approvedNotification().semesterId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("표시 가능한 행이 여럿이면 최신 학기 알림을 보여준다")
        void picksLatestSemesterAmongVisibleRows() {
            MemberV3 member = MemberFixture.regular(1L);
            Semester current = SemesterFixture.inProgress(1L, 2026, SemesterType.FIRST);
            Semester recruiting = SemesterFixture.recruitingNow(2L, 2026, SemesterType.SECOND);
            SemesterMemberV3 currentRow = SemesterMemberV3.createApprovedSemesterMember(current, member);
            SemesterMemberV3 recruitingRow = SemesterMemberV3.createApprovedSemesterMember(recruiting, member);

            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));
            when(semesterMemberV3Repository.findByMemberAndHasApprovedNotificationTrue(member))
                    .thenReturn(List.of(currentRow, recruitingRow));

            var myInfo = authService.getMyInfo();

            assertThat(myInfo.approvedNotification().semesterId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("과거 학기의 읽지 않은 알림만 있으면 표시하지 않는다")
        void hidesStalePastSemesterNotification() {
            MemberV3 member = MemberFixture.regular(1L);
            Semester current = SemesterFixture.inProgress(1L, 2026, SemesterType.FIRST);
            Semester past = SemesterFixture.closed(3L);
            past.updateRecruitment(SemesterRecruitment.createSemesterRecruitment(
                    new DateRange(TODAY.minusDays(14), TODAY.minusDays(4))));
            SemesterMemberV3 staleRow = SemesterMemberV3.createApprovedSemesterMember(past, member);

            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(current));
            when(semesterMemberV3Repository.findByMemberAndHasApprovedNotificationTrue(member))
                    .thenReturn(List.of(staleRow));

            var myInfo = authService.getMyInfo();

            assertThat(myInfo.approvedNotification()).isNull();
        }

        @Test
        @DisplayName("현재 학기가 없어도 모집 학기 알림은 표시된다")
        void showsNotificationWithoutCurrentSemester() {
            MemberV3 member = MemberFixture.regular(1L);
            Semester recruiting = SemesterFixture.recruitingNow(2L, 2026, SemesterType.SECOND);
            SemesterMemberV3 approved = SemesterMemberV3.createApprovedSemesterMember(recruiting, member);

            when(memberUtil.getCurrentMemberOrThrow()).thenReturn(member);
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());
            when(semesterMemberV3Repository.findByMemberAndHasApprovedNotificationTrue(member))
                    .thenReturn(List.of(approved));

            var myInfo = authService.getMyInfo();

            assertThat(myInfo.approvedNotification()).isNotNull();
            assertThat(myInfo.approvedNotification().semesterId()).isEqualTo(2L);
        }
    }

    @Nested
    @DisplayName("기타 인증")
    class Misc {

        @Test
        @DisplayName("getMyInfo - 로그인 회원이 없으면 JWT_TOKEN_MISSING")
        void getMyInfo_noMember() {
            when(memberUtil.getCurrentMemberOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> authService.getMyInfo())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("refreshJwtAndRotate - refresh 쿠키가 없으면 INVALID_REFRESH_TOKEN")
        void refresh_noCookie() {
            HttpServletResponse response = org.mockito.Mockito.mock(HttpServletResponse.class);

            assertThatThrownBy(() -> authService.refreshJwtAndRotate(null, response))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_REFRESH_TOKEN);
        }
    }
}
