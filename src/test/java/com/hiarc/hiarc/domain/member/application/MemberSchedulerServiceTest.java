package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.SemesterFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link MemberSchedulerService} 학기 롤오버 단위 테스트.
 *
 * <p>{@code @Scheduled} 와 무관하게 public 메서드를 직접 호출한다. 메서드는 내부에서 예외를 삼키므로(try/catch), 부수효과(엔티티 상태 변화·저장)로
 * 검증한다. getCurrentSemester 는 롤오버 중 두 번 호출되므로 한 번의 스터빙으로 동일 객체를 반환한다.
 */
@ExtendWith(MockitoExtension.class)
class MemberSchedulerServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private SemesterRepository semesterRepository;

    @Mock
    private com.hiarc.hiarc.global.util.SemesterUtil semesterUtil;

    @InjectMocks
    private MemberSchedulerService scheduler;

    private final Semester current = SemesterFixture.inProgress(1L);

    /** 모든 회원 권한 쿼리를 빈 목록으로 스터빙(항상 호출되므로). */
    private void stubEmptyMemberQueries() {
        when(memberRepository.findByMemberRoleOrMemberRole(MemberRole.REGULAR, MemberRole.ADMIN))
                .thenReturn(List.of());
        when(semesterMemberRepository.findBySemesterAndAdminRoleNotNone(current))
                .thenReturn(List.of());
        when(semesterMemberRepository.findBySemesterAndAdminRoleNone(current)).thenReturn(List.of());
    }

    @Test
    @DisplayName("현재 학기를 CLOSED로, 다음(준비중) 학기를 IN_PROGRESS로 전환한다")
    void rolloverStartsNextSemester() {
        Semester next = SemesterFixture.preparing(2L);
        when(semesterUtil.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterUtil.findNextSemester(current)).thenReturn(Optional.of(next));
        stubEmptyMemberQueries();

        scheduler.updateRegularMembersToAssociate();

        assertThat(current.getSemesterStatus()).isEqualTo(ActiveStatus.CLOSED);
        assertThat(next.getSemesterStatus()).isEqualTo(ActiveStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("다음 학기가 없으면 createNextSemester로 생성 후 IN_PROGRESS로 시작한다")
    void rolloverCreatesNextSemester() {
        Semester createdNext = Semester.createSemester(2026, current.getSemesterType());
        when(semesterUtil.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterUtil.findNextSemester(current)).thenReturn(Optional.empty());
        when(semesterRepository.save(any(Semester.class))).thenReturn(createdNext);
        stubEmptyMemberQueries();

        scheduler.updateRegularMembersToAssociate();

        verify(semesterRepository).save(any(Semester.class));
        assertThat(createdNext.getSemesterStatus()).isEqualTo(ActiveStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("REGULAR/ADMIN 회원은 ASSOCIATE로 강등하되 공식 계정은 제외한다")
    void demotesRegularsExceptOfficial() {
        Member normal = MemberFixture.regular(1L); // email member1@hiarc.test
        Member official = Member.builder()
                .id(2L)
                .memberRole(MemberRole.ADMIN)
                .adminRole(AdminRole.PRESIDENT)
                .email("hiarc.official@gmail.com")
                .build();
        when(semesterUtil.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterUtil.findNextSemester(current)).thenReturn(Optional.of(SemesterFixture.preparing(2L)));
        when(memberRepository.findByMemberRoleOrMemberRole(MemberRole.REGULAR, MemberRole.ADMIN))
                .thenReturn(List.of(normal, official));
        when(semesterMemberRepository.findBySemesterAndAdminRoleNotNone(current))
                .thenReturn(List.of());
        when(semesterMemberRepository.findBySemesterAndAdminRoleNone(current)).thenReturn(List.of());

        scheduler.updateRegularMembersToAssociate();

        assertThat(normal.getMemberRole()).isEqualTo(MemberRole.ASSOCIATE);
        assertThat(normal.getAdminRole()).isEqualTo(AdminRole.NONE);
        assertThat(official.getMemberRole()).isEqualTo(MemberRole.ADMIN); // 제외됨
    }

    @Test
    @DisplayName("현재 학기 ADMIN SemesterMember의 회원을 ADMIN으로 재승격한다")
    void repromotesAdmins() {
        Member member = Member.builder()
                .id(3L)
                .memberRole(MemberRole.ASSOCIATE)
                .adminRole(AdminRole.NONE)
                .build();
        SemesterMember adminSm = SemesterMember.createAdminSemesterMember(current, member, AdminRole.SECRETARY);
        when(semesterUtil.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterUtil.findNextSemester(current)).thenReturn(Optional.of(SemesterFixture.preparing(2L)));
        when(memberRepository.findByMemberRoleOrMemberRole(MemberRole.REGULAR, MemberRole.ADMIN))
                .thenReturn(List.of());
        when(semesterMemberRepository.findBySemesterAndAdminRoleNotNone(current))
                .thenReturn(List.of(adminSm));
        when(semesterMemberRepository.findBySemesterAndAdminRoleNone(current)).thenReturn(List.of());

        scheduler.updateRegularMembersToAssociate();

        assertThat(member.getMemberRole()).isEqualTo(MemberRole.ADMIN);
        assertThat(member.getAdminRole()).isEqualTo(AdminRole.SECRETARY);
    }

    @Test
    @DisplayName("APPROVED 상태의 비-관리자 SemesterMember 회원을 REGULAR로 재승격한다")
    void repromotesApprovedToRegular() {
        Member member = Member.builder()
                .id(4L)
                .memberRole(MemberRole.ASSOCIATE)
                .adminRole(AdminRole.NONE)
                .build();
        SemesterMember approvedSm = SemesterMember.createApprovedSemesterMember(current, member);
        when(semesterUtil.getCurrentSemester()).thenReturn(Optional.of(current));
        when(semesterUtil.findNextSemester(current)).thenReturn(Optional.of(SemesterFixture.preparing(2L)));
        when(memberRepository.findByMemberRoleOrMemberRole(MemberRole.REGULAR, MemberRole.ADMIN))
                .thenReturn(List.of());
        when(semesterMemberRepository.findBySemesterAndAdminRoleNotNone(current))
                .thenReturn(List.of());
        when(semesterMemberRepository.findBySemesterAndAdminRoleNone(current)).thenReturn(List.of(approvedSm));

        scheduler.updateRegularMembersToAssociate();

        assertThat(member.getMemberRole()).isEqualTo(MemberRole.REGULAR);
    }
}
