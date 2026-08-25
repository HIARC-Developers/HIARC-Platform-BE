package com.hiarc.hiarc.domain.semester.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link SemesterMember} 엔티티 단위 테스트.
 *
 * <p>지원 상태 전이에 따른 회원 역할 변화, 승인 알림 만료 처리를 검증한다. private builder 이므로 정적 팩토리로 생성한다.
 */
class SemesterMemberTest {

    private static final LocalDate TODAY = LocalDate.now();

    private Semester semesterWithRecruitmentEnd(LocalDate recruitmentEnd) {
        SemesterRecruitment recruitment = SemesterRecruitment.createSemesterRecruitment(
                new DateRange(recruitmentEnd.minusDays(7), recruitmentEnd));
        Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
        semester.updateRecruitment(recruitment);
        return semester;
    }

    @Nested
    @DisplayName("updateApplicationStatus() 상태 전이 — 등급 반영은 이벤트 핸들러 전담(M3-B2 절단)")
    class UpdateApplicationStatus {

        @Test
        @DisplayName("APPROVED로 바꾸면 승인 알림이 켜지고 회원 역할은 직접 변경하지 않는다")
        void approved_turnsOnNotificationWithoutTouchingRole() {
            Member member = MemberFixture.guest(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            SemesterMember semesterMember = SemesterMember.createPendingSemesterMember(semester, member);

            semesterMember.updateApplicationStatus(ApplicationStatus.APPROVED);

            assertThat(semesterMember.getApplicationStatus()).isEqualTo(ApplicationStatus.APPROVED);
            assertThat(semesterMember.getHasApprovedNotification()).isTrue();
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.GUEST); // 타 애그리거트 직접 변이 없음
        }

        @Test
        @DisplayName("REJECTED로 바꾸면 승인 알림이 꺼지고 회원 역할은 직접 변경하지 않는다")
        void rejected_turnsOffNotificationWithoutTouchingRole() {
            Member member = MemberFixture.regular(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.updateApplicationStatus(ApplicationStatus.REJECTED);

            assertThat(semesterMember.getApplicationStatus()).isEqualTo(ApplicationStatus.REJECTED);
            assertThat(semesterMember.getHasApprovedNotification()).isFalse();
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.REGULAR); // 타 애그리거트 직접 변이 없음
        }

        @Test
        @DisplayName("PENDING_APPROVAL로 바꾸면 승인 알림이 꺼진다")
        void pending_turnsOffNotification() {
            Member member = MemberFixture.regular(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.updateApplicationStatus(ApplicationStatus.PENDING_APPROVAL);

            assertThat(semesterMember.getHasApprovedNotification()).isFalse();
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.REGULAR);
        }
    }

    @Nested
    @DisplayName("readApprovedNotification() 만료 경계")
    class ReadApprovedNotification {

        @Test
        @DisplayName("모집 마감 + 3일 이내이면 알림이 유지된다")
        void withinExpiry_keepsNotification() {
            Member member = MemberFixture.regular(1L);
            // 모집 마감이 오늘 → 만료일은 오늘+3일 → 아직 만료 아님
            Semester semester = semesterWithRecruitmentEnd(TODAY);
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.readApprovedNotification();

            assertThat(semesterMember.getHasApprovedNotification()).isTrue();
        }

        @Test
        @DisplayName("모집 마감 + 3일이 지나면 알림이 사라진다")
        void afterExpiry_clearsNotification() {
            Member member = MemberFixture.regular(1L);
            // 모집 마감이 4일 전 → 만료일은 어제 → 만료됨
            Semester semester = semesterWithRecruitmentEnd(TODAY.minusDays(4));
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.readApprovedNotification();

            assertThat(semesterMember.getHasApprovedNotification()).isFalse();
        }

        @Test
        @DisplayName("모집 정보가 없으면 알림이 사라진다")
        void noRecruitment_clearsNotification() {
            Member member = MemberFixture.regular(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.readApprovedNotification();

            assertThat(semesterMember.getHasApprovedNotification()).isFalse();
        }
    }
}
