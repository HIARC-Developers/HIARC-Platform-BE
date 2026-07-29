package com.hiarc.hiarc.domain.member.application.handler;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.service.MemberRolePolicy;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberAdminRoleChangedEvent;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberStatusChangedEvent;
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

    @Autowired
    private MemberRolePolicy memberRolePolicy;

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

    @Test
    @DisplayName("승인 상태 변경 시 registerEvent+명시적 save로 이벤트가 발행되고 핸들러가 등급을 파생한다")
    void semesterMemberStatusChanged_derivesRole() {
        Semester semester = semesterRepository.save(SemesterFixture.recruitingNow());
        Member applicant = memberRepository.save(MemberFixture.regularNamed("applicant"));
        applicant.updateMemberRole(MemberRole.ASSOCIATE);
        SemesterMember semesterMember =
                semesterMemberRepository.save(SemesterMember.createPendingSemesterMember(semester, applicant));

        semesterMember.updateApplicationStatus(ApplicationStatus.APPROVED);
        semesterMemberRepository.save(semesterMember); // registerEvent는 명시적 save 시에만 발행된다
        commitAndFireListeners();

        assertThat(memberRepository.findById(applicant.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.REGULAR);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("거절 상태 변경도 동일 경로로 ASSOCIATE를 파생한다")
    void semesterMemberRejected_derivesAssociate() {
        Semester semester = semesterRepository.save(SemesterFixture.recruitingNow());
        Member applicant = memberRepository.save(MemberFixture.regularNamed("rejected"));
        SemesterMember semesterMember =
                semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, applicant));

        semesterMember.updateApplicationStatus(ApplicationStatus.REJECTED);
        semesterMemberRepository.save(semesterMember);
        commitAndFireListeners();

        assertThat(memberRepository.findById(applicant.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.ASSOCIATE);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("명시적 save 없이 dirty checking만으로는 이벤트가 발행되지 않는다 (함정 고정)")
    void dirtyCheckingOnly_doesNotPublish() {
        Semester semester = semesterRepository.save(SemesterFixture.recruitingNow());
        Member applicant = memberRepository.save(MemberFixture.regularNamed("dirty"));
        SemesterMember semesterMember =
                semesterMemberRepository.save(SemesterMember.createPendingSemesterMember(semester, applicant));
        jdbcTemplate.update("DELETE FROM event_publication"); // save(신규 영속화)까지의 발행 이력 제거

        semesterMember.updateApplicationStatus(ApplicationStatus.APPROVED);
        commitAndFireListeners(); // save 없이 커밋 — 상태는 dirty checking으로 반영되지만 이벤트는 유실

        Integer total = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM event_publication", Integer.class);
        assertThat(total).isZero();
    }

    @Test
    @DisplayName("운영진 임명 시 등급 ADMIN + 직책이 파생된다")
    void adminRoleChanged_appointment_derivesAdmin() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());
        Member appointee = memberRepository.save(MemberFixture.regularNamed("appointee"));
        appointee.updateMemberRole(MemberRole.ASSOCIATE);
        SemesterMember semesterMember = semesterMemberRepository.save(
                SemesterMember.createAdminSemesterMember(semester, appointee, AdminRole.SECRETARY));

        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(semesterMember.getId(), appointee.getId()));
        commitAndFireListeners();

        Member reloaded = memberRepository.findById(appointee.getId()).orElseThrow();
        assertThat(reloaded.getMemberRole()).isEqualTo(MemberRole.ADMIN);
        assertThat(reloaded.getAdminRole()).isEqualTo(AdminRole.SECRETARY);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("운영진 해제 시 신청 상태가 APPROVED면 REGULAR를 파생한다")
    void adminRoleChanged_removalFromApproved_derivesRegular() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());
        Member former = memberRepository.save(MemberFixture.regularNamed("former"));
        former.updateMemberRole(MemberRole.ADMIN);
        former.updateAdminRole(AdminRole.PRESIDENT);
        SemesterMember semesterMember =
                semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, former));

        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(semesterMember.getId(), former.getId()));
        commitAndFireListeners();

        Member reloaded = memberRepository.findById(former.getId()).orElseThrow();
        assertThat(reloaded.getMemberRole()).isEqualTo(MemberRole.REGULAR);
        assertThat(reloaded.getAdminRole()).isEqualTo(AdminRole.NONE);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("운영진 해제 시 신청 상태가 APPROVED가 아니면 ASSOCIATE를 파생한다 (REGULAR 하드코딩 불일치 고정)")
    void adminRoleChanged_removalFromPending_derivesAssociate() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());
        Member former = memberRepository.save(MemberFixture.regularNamed("pendingFormer"));
        former.updateMemberRole(MemberRole.ADMIN);
        former.updateAdminRole(AdminRole.STAFF);
        SemesterMember semesterMember =
                semesterMemberRepository.save(SemesterMember.createPendingSemesterMember(semester, former));

        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(semesterMember.getId(), former.getId()));
        commitAndFireListeners();

        Member reloaded = memberRepository.findById(former.getId()).orElseThrow();
        assertThat(reloaded.getMemberRole()).isEqualTo(MemberRole.ASSOCIATE);
        assertThat(reloaded.getAdminRole()).isEqualTo(AdminRole.NONE);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("직책 변경 이벤트가 중복 발행되어도 현재 상태 재파생이라 같은 결과로 수렴한다 (멱등)")
    void adminRoleChanged_duplicateEvents_convergeToSameResult() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());
        Member appointee = memberRepository.save(MemberFixture.regularNamed("dupAppointee"));
        appointee.updateMemberRole(MemberRole.ASSOCIATE);
        SemesterMember semesterMember = semesterMemberRepository.save(
                SemesterMember.createAdminSemesterMember(semester, appointee, AdminRole.VICE_PRESIDENT));

        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(semesterMember.getId(), appointee.getId()));
        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(semesterMember.getId(), appointee.getId()));
        commitAndFireListeners();

        Member reloaded = memberRepository.findById(appointee.getId()).orElseThrow();
        assertThat(reloaded.getMemberRole()).isEqualTo(MemberRole.ADMIN);
        assertThat(reloaded.getAdminRole()).isEqualTo(AdminRole.VICE_PRESIDENT);
        assertThat(completedPublicationCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("대상 SemesterMember가 없으면 예외 없이 조용히 완료 처리된다")
    void adminRoleChanged_missingSemesterMember_completesQuietly() {
        Member untouched = memberRepository.save(MemberFixture.regularNamed("noSemesterMember"));

        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(999_999L, untouched.getId()));
        commitAndFireListeners();

        assertThat(memberRepository.findById(untouched.getId()).orElseThrow().getMemberRole())
                .isEqualTo(MemberRole.REGULAR);
        assertThat(completedPublicationCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("운영진 임명·해제 · 가입 승인 · 학기 롤오버 4개 경로가 모두 동일한 MemberRolePolicy 결과로 수렴한다")
    void allPaths_convergeToSameMemberRolePolicyResult() {
        Semester semester = semesterRepository.save(SemesterFixture.inProgress());

        // ① 운영진 임명 경로 (SemesterMemberAdminRoleChangedEvent)
        Member appointed = memberRepository.save(MemberFixture.regularNamed("pathAppointed"));
        appointed.updateMemberRole(MemberRole.ASSOCIATE);
        SemesterMember appointedSm = semesterMemberRepository.save(
                SemesterMember.createAdminSemesterMember(semester, appointed, AdminRole.SECRETARY));

        // ② 운영진 해제 경로 — 신청 상태가 PENDING_APPROVAL이라 정책상 ASSOCIATE
        Member removed = memberRepository.save(MemberFixture.regularNamed("pathRemoved"));
        removed.updateMemberRole(MemberRole.ADMIN);
        removed.updateAdminRole(AdminRole.STAFF);
        SemesterMember removedSm =
                semesterMemberRepository.save(SemesterMember.createPendingSemesterMember(semester, removed));

        // ③ 가입 승인 경로 (SemesterMemberStatusChangedEvent)
        Member approved = memberRepository.save(MemberFixture.regularNamed("pathApproved"));
        approved.updateMemberRole(MemberRole.ASSOCIATE);
        SemesterMember approvedSm =
                semesterMemberRepository.save(SemesterMember.createApprovedSemesterMember(semester, approved));

        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(appointedSm.getId(), appointed.getId()));
        eventPublisher.publishEvent(new SemesterMemberAdminRoleChangedEvent(removedSm.getId(), removed.getId()));
        eventPublisher.publishEvent(
                new SemesterMemberStatusChangedEvent(approvedSm.getId(), approved.getId(), ApplicationStatus.APPROVED));
        // ④ 학기 롤오버 경로 — 전량 재계산이 위 세 경로의 결과를 덮어써도 같은 값이어야 한다
        eventPublisher.publishEvent(new SemesterStartedEvent(semester.getId()));
        commitAndFireListeners();

        assertRoleMatchesPolicy(appointed.getId(), AdminRole.SECRETARY, ApplicationStatus.APPROVED);
        assertRoleMatchesPolicy(removed.getId(), AdminRole.NONE, ApplicationStatus.PENDING_APPROVAL);
        assertRoleMatchesPolicy(approved.getId(), AdminRole.NONE, ApplicationStatus.APPROVED);
        assertThat(completedPublicationCount()).isEqualTo(4);
    }

    private void assertRoleMatchesPolicy(Long memberId, AdminRole adminRole, ApplicationStatus status) {
        assertThat(memberRepository.findById(memberId).orElseThrow().getMemberRole())
                .isEqualTo(memberRolePolicy.derive(adminRole, status));
    }
}
