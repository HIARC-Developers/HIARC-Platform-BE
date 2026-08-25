package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.OauthProvider;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamResponse;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link LinearSolveTeamJoinService} 단위 테스트.
 *
 * <p>가드는 전부 <b>조용히 반환</b>해야 한다 — 재실행이 무의미한 경우에 예외를 던지면 {@code EventRetryManager} 가 같은 실패를 반복한다.
 */
@ExtendWith(MockitoExtension.class)
class LinearSolveTeamJoinServiceTest {

    private static final Long SEMESTER_MEMBER_ID = 7L;
    private static final Long MEMBER_ID = 5L;
    private static final String SUB = "oauth-5";

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private LinearSolvePartnerService linearSolvePartnerService;

    @InjectMocks
    private LinearSolveTeamJoinService linearSolveTeamJoinService;

    private static SemesterMember semesterMember(Member member, ApplicationStatus status) {
        Semester semester = SemesterFixture.inProgress(1L);
        SemesterMember semesterMember = SemesterMember.createPendingSemesterMember(semester, member);
        semesterMember.updateApplicationStatusOnly(status);
        ReflectionTestUtils.setField(semesterMember, "id", SEMESTER_MEMBER_ID);
        return semesterMember;
    }

    private void givenApproved(Member member) {
        given(semesterMemberRepository.findById(SEMESTER_MEMBER_ID))
                .willReturn(Optional.of(semesterMember(member, ApplicationStatus.APPROVED)));
    }

    @Test
    @DisplayName("학회원이 없으면 파사드를 부르지 않고 조용히 반환한다")
    void skipsWhenSemesterMemberMissing() {
        given(semesterMemberRepository.findById(SEMESTER_MEMBER_ID)).willReturn(Optional.empty());

        assertThatCode(() -> linearSolveTeamJoinService.join(SEMESTER_MEMBER_ID))
                .doesNotThrowAnyException();

        verifyNoInteractions(linearSolvePartnerService);
    }

    @Test
    @DisplayName("승인 상태가 아니면 건너뛴다 — 발행 후 승인이 되돌려졌을 수 있다")
    void skipsWhenNotApproved() {
        given(semesterMemberRepository.findById(SEMESTER_MEMBER_ID))
                .willReturn(Optional.of(
                        semesterMember(MemberFixture.regular(MEMBER_ID), ApplicationStatus.PENDING_APPROVAL)));

        linearSolveTeamJoinService.join(SEMESTER_MEMBER_ID);

        verifyNoInteractions(linearSolvePartnerService);
    }

    @Test
    @DisplayName("레거시 GOOGLE 회원은 건너뛴다 — oauthId 가 Google sub 라 보내면 엉뚱한 사람이 편입된다")
    void skipsLegacyGoogleMember() {
        Member legacy = MemberFixture.regular(MEMBER_ID);
        ReflectionTestUtils.setField(legacy, "oauthProvider", OauthProvider.GOOGLE);
        givenApproved(legacy);

        linearSolveTeamJoinService.join(SEMESTER_MEMBER_ID);

        verifyNoInteractions(linearSolvePartnerService);
    }

    @Test
    @DisplayName("sub 가 비면 건너뛴다")
    void skipsWhenSubBlank() {
        Member member = MemberFixture.regular(MEMBER_ID);
        ReflectionTestUtils.setField(member, "oauthId", "  ");
        givenApproved(member);

        linearSolveTeamJoinService.join(SEMESTER_MEMBER_ID);

        verifyNoInteractions(linearSolvePartnerService);
    }

    @Test
    @DisplayName("정상이면 회원의 sub 를 그대로 넘겨 가입시킨다")
    void joinsWithMemberSub() {
        givenApproved(MemberFixture.regular(MEMBER_ID));
        given(linearSolvePartnerService.joinTeam(SUB)).willReturn(new JoinTeamResponse(true, 42));

        linearSolveTeamJoinService.join(SEMESTER_MEMBER_ID);

        verify(linearSolvePartnerService).joinTeam(SUB);
    }

    @Test
    @DisplayName("재시도로 해소될 수 있는 오류는 그대로 전파한다 — 미완료로 남아 EventRetryManager 가 재제출한다")
    void rethrowsRetryableFailure() {
        givenApproved(MemberFixture.regular(MEMBER_ID));
        given(linearSolvePartnerService.joinTeam(SUB))
                .willThrow(new GeneralException(ErrorStatus.LINEARSOLVE_API_ERROR));

        assertThatThrownBy(() -> linearSolveTeamJoinService.join(SEMESTER_MEMBER_ID))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus.LINEARSOLVE_API_ERROR);
    }

    @Test
    @DisplayName("409(already_in_another_team 등)는 삼키고 정상 반환한다 — 다시 보내도 같은 답이 온다")
    void swallowsNonRetryableConflict() {
        givenApproved(MemberFixture.regular(MEMBER_ID));
        given(linearSolvePartnerService.joinTeam(SUB))
                .willThrow(new GeneralException(ErrorStatus.LINEARSOLVE_CONFLICT));

        assertThatCode(() -> linearSolveTeamJoinService.join(SEMESTER_MEMBER_ID))
                .doesNotThrowAnyException();

        verify(linearSolvePartnerService).joinTeam(SUB);
    }
}
