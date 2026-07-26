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
        return Semester.builder()
                .semesterYear(2025)
                .semesterType(SemesterType.FIRST)
                .recruitment(recruitment)
                .build();
    }

    @Nested
    @DisplayName("updateApplicationStatusWithMemberRole() 상태×역할 전이")
    class UpdateApplicationStatusWithMemberRole {

        @Test
        @DisplayName("APPROVED로 바꾸면 회원 역할이 REGULAR가 되고 승인 알림이 켜진다")
        void approved_makesRegular() {
            Member member = MemberFixture.guest(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            SemesterMember semesterMember = SemesterMember.createPendingSemesterMember(semester, member);

            semesterMember.updateApplicationStatusWithMemberRole(ApplicationStatus.APPROVED);

            assertThat(semesterMember.getApplicationStatus()).isEqualTo(ApplicationStatus.APPROVED);
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.REGULAR);
            assertThat(semesterMember.getHasApprovedNotification()).isTrue();
        }

        @Test
        @DisplayName("REJECTED로 바꾸면 회원 역할이 ASSOCIATE가 되고 승인 알림이 꺼진다")
        void rejected_makesAssociate() {
            Member member = MemberFixture.regular(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.updateApplicationStatusWithMemberRole(ApplicationStatus.REJECTED);

            assertThat(semesterMember.getApplicationStatus()).isEqualTo(ApplicationStatus.REJECTED);
            assertThat(member.getMemberRole()).isEqualTo(MemberRole.ASSOCIATE);
            assertThat(semesterMember.getHasApprovedNotification()).isFalse();
        }

        @Test
        @DisplayName("PENDING_APPROVAL로 바꾸면 회원 역할이 ASSOCIATE가 된다")
        void pending_makesAssociate() {
            Member member = MemberFixture.regular(1L);
            Semester semester = Semester.createSemester(2025, SemesterType.FIRST);
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.updateApplicationStatusWithMemberRole(ApplicationStatus.PENDING_APPROVAL);

            assertThat(member.getMemberRole()).isEqualTo(MemberRole.ASSOCIATE);
            assertThat(semesterMember.getHasApprovedNotification()).isFalse();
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
            Semester semester = Semester.builder()
                    .semesterYear(2025)
                    .semesterType(SemesterType.FIRST)
                    .recruitment(null)
                    .build();
            SemesterMember semesterMember = SemesterMember.createApprovedSemesterMember(semester, member);

            semesterMember.readApprovedNotification();

            assertThat(semesterMember.getHasApprovedNotification()).isFalse();
        }
    }
}
