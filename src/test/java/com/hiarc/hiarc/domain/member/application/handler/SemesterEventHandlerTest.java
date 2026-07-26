package com.hiarc.hiarc.domain.member.application.handler;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterStartedEvent;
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
 * {@link SemesterEventHandler} 통합 테스트.
 *
 * <p>{@code @ApplicationModuleListener}는 AFTER_COMMIT에 발화하므로 {@link TestTransaction}으로 커밋을 강제한다. 비동기 실행은
 * M0-5 하네스(SyncTaskExecutor)로 동기 치환되어 커밋 직후 같은 스레드에서 결정적으로 실행된다. 커밋된 데이터는 공유 H2를 오염시키지 않도록
 * {@code @AfterEach}에서 정리한다.
 */
class SemesterEventHandlerTest extends IntegrationTestSupport {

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

    @Test
    @DisplayName("SemesterStartedEvent 수신 시 신학기 상태로 전체 회원 등급을 재계산하고 event_publication이 완료된다")
    void recalculatesAllMemberRoles() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());
        Member demoted = memberRepository.save(MemberFixture.regularNamed("demoted")); // 신학기 미가입 → 강등 대상
        Member approved = memberRepository.save(MemberFixture.regularNamed("approved"));
        approved.updateMemberRole(MemberRole.ASSOCIATE); // 승격 검증을 위해 준회원에서 시작
        Member secretary = memberRepository.save(MemberFixture.regularNamed("secretary"));
        Member official = memberRepository.save(MemberFixture.officialAdmin(null));
        semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, approved));
        semesterMemberRepository.save(
                SemesterMember.createAdminSemesterMember(semester, secretary, AdminRole.SECRETARY));

        eventPublisher.publishEvent(new SemesterStartedEvent(semester.getId()));
        commitAndFireListeners();

        assertThat(memberRepository.findById(demoted.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.ASSOCIATE);
        assertThat(memberRepository.findById(approved.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.REGULAR);
        Member reloadedSecretary = memberRepository.findById(secretary.getId()).orElseThrow();
        assertThat(reloadedSecretary.getMemberRole()).isEqualTo(MemberRole.ADMIN);
        assertThat(reloadedSecretary.getAdminRole()).isEqualTo(AdminRole.SECRETARY);
        assertThat(memberRepository.findById(official.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.ADMIN); // 공식 계정은 강등 제외
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 이벤트가 중복 발행되어도 전량 재계산이라 같은 결과로 수렴한다 (멱등)")
    void duplicateEvents_convergeToSameResult() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());
        Member approved = memberRepository.save(MemberFixture.regularNamed("approved"));
        approved.updateMemberRole(MemberRole.ASSOCIATE);
        semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, approved));

        eventPublisher.publishEvent(new SemesterStartedEvent(semester.getId()));
        eventPublisher.publishEvent(new SemesterStartedEvent(semester.getId()));
        commitAndFireListeners();

        assertThat(memberRepository.findById(approved.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.REGULAR);
        assertThat(completedPublicationCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("대상 학기가 없으면 예외 없이 조용히 완료 처리된다")
    void missingSemester_completesQuietly() {
        Member untouched = memberRepository.save(MemberFixture.regularNamed("untouched"));

        eventPublisher.publishEvent(new SemesterStartedEvent(999_999L));
        commitAndFireListeners();

        assertThat(memberRepository.findById(untouched.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.REGULAR);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }
}
