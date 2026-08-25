package com.hiarc.hiarc.domain.member.application.handler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamResponse;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;

/**
 * {@link LinearSolveTeamEventListener} 통합 테스트.
 *
 * <p>{@code @ApplicationModuleListener} 는 AFTER_COMMIT 에 발화하므로 {@link TestTransaction} 으로 커밋을 강제한다.
 * LinearSolve 실호출은 부모의 {@code @MockitoBean LinearSolvePartnerService} 가 막는다.
 */
class LinearSolveTeamEventListenerTest extends IntegrationTestSupport {

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterMemberRepository semesterMemberRepository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanUpCommittedData() {
        jdbcTemplate.update("DELETE FROM event_publication");
        jdbcTemplate.update("DELETE FROM semester_member");
        jdbcTemplate.update("DELETE FROM member");
        jdbcTemplate.update("DELETE FROM rating");
        jdbcTemplate.update("DELETE FROM semester");
    }

    private void commitAndFireListeners() {
        TestTransaction.flagForCommit();
        TestTransaction.end();
    }

    private int completedPublicationCount() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_publication WHERE completion_date IS NOT NULL", Integer.class);
        return count == null ? 0 : count;
    }

    private SemesterMember approvedSemesterMember() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());
        Member member = memberRepository.save(MemberFixture.regular(null, "gildong"));
        return semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, member));
    }

    @Test
    @DisplayName("승인 이벤트를 받으면 회원의 sub 로 팀에 가입시키고 event_publication 이 완료된다")
    void joinsTeamOnApproval() {
        SemesterMember approved = approvedSemesterMember();
        String sub = approved.getMember().getOauthId();
        given(linearSolvePartnerService.joinTeam(sub)).willReturn(new JoinTeamResponse(true, 42));

        eventPublisher.publishEvent(new SemesterMemberApprovedEvent(
                approved.getId(), approved.getMember().getId()));
        commitAndFireListeners();

        verify(linearSolvePartnerService).joinTeam(sub);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("재시도 불가 오류(409)여도 이벤트는 완료 처리된다 — 실패는 ERROR 로그로만 남는다(PLAN §6.2)")
    void completesEvenWhenJoinFailsUnrecoverably() {
        SemesterMember approved = approvedSemesterMember();
        String sub = approved.getMember().getOauthId();
        given(linearSolvePartnerService.joinTeam(sub))
                .willThrow(new GeneralException(ErrorStatus.LINEARSOLVE_CONFLICT));

        eventPublisher.publishEvent(new SemesterMemberApprovedEvent(
                approved.getId(), approved.getMember().getId()));
        commitAndFireListeners();

        verify(linearSolvePartnerService).joinTeam(sub);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }
}
