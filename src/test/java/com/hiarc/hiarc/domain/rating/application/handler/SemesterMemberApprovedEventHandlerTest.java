package com.hiarc.hiarc.domain.rating.application.handler;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.application.refresh.RatingRefreshQueue;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;

/**
 * {@link SemesterMemberApprovedEventHandler} 통합 테스트.
 *
 * <p>{@code @ApplicationModuleListener} 는 커밋 뒤에 실행되므로 {@link TestTransaction} 으로 커밋한다. 큐는 컨텍스트가 공유하는 빈이라 앞뒤로
 * 비운다. 다른 테스트의 승인도 이 핸들러를 거쳐 큐에 들어올 수 있기 때문이다.
 */
class SemesterMemberApprovedEventHandlerTest extends IntegrationTestSupport {

    @Autowired
    private RatingRefreshQueue queue;

    @Autowired
    private SemesterRepository semesterRepository;

    @Autowired
    private SemesterMemberV3Repository semesterMemberV3Repository;

    @Autowired
    private MemberV3Repository memberV3Repository;

    @Autowired
    private ApplicationEventPublisher eventPublisher;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    @AfterEach
    void drainQueue() {
        while (queue.poll() != null) {
            // 빈 큐에서 시작하고 끝낸다.
        }
    }

    @AfterEach
    void cleanUpCommittedData() {
        jdbcTemplate.update("DELETE FROM event_publication");
        jdbcTemplate.update("DELETE FROM semester_member_v3");
        jdbcTemplate.update("DELETE FROM member_v3");
        jdbcTemplate.update("DELETE FROM semester");
    }

    private SemesterMemberV3 approvedIn(Semester semester, String name) {
        MemberV3 member = memberV3Repository.save(MemberFixture.regularNamed(name));
        return semesterMemberV3Repository.save(SemesterMemberV3.createApprovedSemesterMember(semester, member));
    }

    private void publishAndCommit(SemesterMemberV3 semesterMember) {
        eventPublisher.publishEvent(new SemesterMemberApprovedEvent(
                semesterMember.getId(), semesterMember.getMember().getId()));
        TestTransaction.flagForCommit();
        TestTransaction.end();
    }

    @Test
    @DisplayName("진행 중인 학기 승인이면 이미 기다리는 회원보다 앞에 넣는다")
    void enqueuesFirst() {
        Semester current = semesterRepository.save(SemesterFixture.inProgress(null, 2026, SemesterType.SECOND));
        SemesterMemberV3 approved = approvedIn(current, "alpha");
        queue.enqueue(-1L);

        publishAndCommit(approved);

        assertThat(queue.poll()).isEqualTo(approved.getMember().getId());
        assertThat(queue.poll()).isEqualTo(-1L);
    }

    @Test
    @DisplayName("지난 학기 승인이면 넣지 않는다")
    void ignoresOtherSemester() {
        semesterRepository.save(SemesterFixture.inProgress(null, 2026, SemesterType.SECOND));
        Semester closed = semesterRepository.save(SemesterFixture.closed());
        SemesterMemberV3 approved = approvedIn(closed, "alpha");

        publishAndCommit(approved);

        assertThat(queue.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("그사이 승인이 취소됐으면 넣지 않는다")
    void ignoresNoLongerApproved() {
        Semester current = semesterRepository.save(SemesterFixture.inProgress(null, 2026, SemesterType.SECOND));
        SemesterMemberV3 approved = approvedIn(current, "alpha");
        approved.updateApplicationStatusOnly(ApplicationStatus.REJECTED);

        publishAndCommit(approved);

        assertThat(queue.isEmpty()).isTrue();
    }

    @Test
    @DisplayName("학회원 기록이 없으면 조용히 끝내고 발행을 완료한다")
    void missingSemesterMember() {
        eventPublisher.publishEvent(new SemesterMemberApprovedEvent(-1L, -1L));
        TestTransaction.flagForCommit();
        TestTransaction.end();

        assertThat(queue.isEmpty()).isTrue();
        Integer incomplete = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM event_publication WHERE completion_date IS NULL", Integer.class);
        assertThat(incomplete).isZero();
    }
}
