package com.hiarc.hiarc.domain.auth.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.auth.dto.request.SignupRequest;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.cookie.CookieProvider;
import com.hiarc.hiarc.global.security.jwt.JwtProvider;
import com.hiarc.hiarc.global.security.jwt.JwtService;
import com.hiarc.hiarc.global.solvedac.SolvedAcService;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link AuthService} 가드절 단위 테스트.
 *
 * <p>{@code SolvedAcService} 는 내부 {@code new RestTemplate()} 로 실제 HTTP 를 호출하므로 반드시 목킹한다(계획 함정 #4).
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
    private MemberRepository memberRepository;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private SolvedAcService solvedAcService;

    @InjectMocks
    private AuthService authService;

    private final Semester recruitingSemester = Semester.createSemester(2026, SemesterType.FIRST);

    private SignupRequest signupRequest() {
        return new SignupRequest(
                "이름",
                "010-1234-5678",
                "C123456",
                "컴퓨터공학과",
                false,
                Grade.FRESHMAN,
                AbsenceStatus.ENROLLED,
                "tourist",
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
        @DisplayName("로그인 회원이 없으면 MEMBER_NOT_FOUND")
        void noMember() {
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(recruitingSemester));
            when(memberUtil.getCurrentMemberId()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("이미 신청했으면 RECRUITMENT_ALREADY_APPLIED")
        void alreadyApplied() {
            Member currentMember = MemberFixture.regular(1L);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(recruitingSemester));
            when(memberUtil.getCurrentMemberId()).thenReturn(Optional.of(1L));
            when(memberRepository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberRepository.findBySemesterAndMember(recruitingSemester, currentMember))
                    .thenReturn(
                            Optional.of(SemesterMember.createPendingSemesterMember(recruitingSemester, currentMember)));

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RECRUITMENT_ALREADY_APPLIED);
        }

        @Test
        @DisplayName("다른 회원이 동일 학번을 사용 중이면 STUDENTID_CONFLICT")
        void studentIdConflict() {
            Member currentMember = MemberFixture.regular(1L);
            Member otherMember = MemberFixture.regular(2L);
            when(semesterQueryService.getCurrentRecruitingSemester()).thenReturn(Optional.of(recruitingSemester));
            when(memberUtil.getCurrentMemberId()).thenReturn(Optional.of(1L));
            when(memberRepository.findById(1L)).thenReturn(Optional.of(currentMember));
            when(semesterMemberRepository.findBySemesterAndMember(recruitingSemester, currentMember))
                    .thenReturn(Optional.empty());
            when(memberRepository.findByStudentId("C123456")).thenReturn(Optional.of(otherMember));

            assertThatThrownBy(() -> authService.signup(signupRequest()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.STUDENTID_CONFLICT);
        }
    }

    @Nested
    @DisplayName("기타 인증")
    class Misc {

        @Test
        @DisplayName("getMyInfo - 로그인 회원이 없으면 MEMBER_NOT_FOUND")
        void getMyInfo_noMember() {
            when(memberUtil.getCurrentMember()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> authService.getMyInfo())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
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
