package com.hiarc.hiarc.domain.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.domain.vo.ScheduledDay;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link Study} 엔티티 단위 테스트.
 *
 * <p>상태·기간 판단이 내부 {@code LocalDate.now()} 에 의존하므로 상대 날짜로 구성한다. 픽스처는 canonical 5분기를 검증하고, null·경계
 * 케이스는 최소 구성 팩토리로 직접 구성한다.
 */
class StudyTest {

    private static final LocalDate TODAY = LocalDate.now();

    /** null·경계 케이스 검증용 최소 구성 스터디. */
    private static Study minimal(
            Boolean isGroupStudy, ScheduledDay scheduledDay, StudyRecruitment recruitment, Boolean isPublic) {
        return Study.createStudy(
                "스터디", null, isGroupStudy, null, null, scheduledDay, null, null, null, null, recruitment, isPublic);
    }

    @Nested
    @DisplayName("getStudyStatus() 5분기")
    class GetStudyStatus {

        @Test
        @DisplayName("비공개(isPublic=false)이면 PREPARING")
        void notPublic_preparing() {
            assertThat(StudyFixture.preparing().getStudyStatus()).isEqualTo(ActiveStatus.PREPARING);
        }

        @Test
        @DisplayName("isPublic이 null이면 PREPARING")
        void publicNull_preparing() {
            Study study = minimal(null, null, null, null);

            assertThat(study.getStudyStatus()).isEqualTo(ActiveStatus.PREPARING);
        }

        @Test
        @DisplayName("공개 + 모집 시작 전이면 PRE_OPEN")
        void beforeRecruiting_preOpen() {
            assertThat(StudyFixture.preOpen().getStudyStatus()).isEqualTo(ActiveStatus.PRE_OPEN);
        }

        @Test
        @DisplayName("공개 + 모집 정보 자체가 없으면 PRE_OPEN(모집 전으로 간주)")
        void recruitmentNull_preOpen() {
            Study study = minimal(null, null, null, true);

            assertThat(study.getStudyStatus()).isEqualTo(ActiveStatus.PRE_OPEN);
        }

        @Test
        @DisplayName("공개 + 모집 진행중이면 RECRUITING")
        void recruitingNow_recruiting() {
            assertThat(StudyFixture.recruiting().getStudyStatus()).isEqualTo(ActiveStatus.RECRUITING);
        }

        @Test
        @DisplayName("공개 + 모집 종료 + 스터디 진행중이면 IN_PROGRESS")
        void afterRecruitingBeforeStudyEnd_inProgress() {
            assertThat(StudyFixture.inProgress().getStudyStatus()).isEqualTo(ActiveStatus.IN_PROGRESS);
        }

        @Test
        @DisplayName("공개 + 모집 종료 + 스터디 종료이면 CLOSED")
        void afterStudyEnd_closed() {
            assertThat(StudyFixture.closed().getStudyStatus()).isEqualTo(ActiveStatus.CLOSED);
        }
    }

    @Nested
    @DisplayName("updateInfo() 부분 갱신")
    class UpdateInfo {

        private Study baseStudy() {
            return Study.createStudy(
                    "원본",
                    null,
                    false,
                    null,
                    new DateRange(TODAY, TODAY.plusDays(30)),
                    ScheduledDay.from(List.of(DayOfWeek.MONDAY)),
                    LocalTime.of(19, 0),
                    false,
                    "Java",
                    "원본 소개",
                    new StudyRecruitment("원본 주의사항", TODAY.minusDays(3), TODAY.minusDays(1)),
                    true);
        }

        @Test
        @DisplayName("null 인자는 기존 값을 유지하고 지정한 값만 갱신한다")
        void onlyProvidedFieldsUpdated() {
            Study study = baseStudy();

            study.updateInfo(null, null, null, null, null, "Python", null, null, null, null, null);

            assertThat(study.getLang()).isEqualTo("Python");
            assertThat(study.getIntroduction()).isEqualTo("원본 소개");
            assertThat(study.getIsPublic()).isTrue();
            assertThat(study.getDateRange().getStartDate()).isEqualTo(TODAY);
            assertThat(study.getDateRange().getEndDate()).isEqualTo(TODAY.plusDays(30));
            assertThat(study.getRecruitment().getPrecaution()).isEqualTo("원본 주의사항");
        }

        @Test
        @DisplayName("시작일만 주면 종료일은 기존 값을 유지한다")
        void partialDateRangeKeepsEndDate() {
            Study study = baseStudy();
            LocalDate newStart = TODAY.plusDays(5);

            study.updateInfo(newStart, null, null, null, null, null, null, null, null, null, null);

            assertThat(study.getDateRange().getStartDate()).isEqualTo(newStart);
            assertThat(study.getDateRange().getEndDate()).isEqualTo(TODAY.plusDays(30));
        }

        @Test
        @DisplayName("주의사항만 주면 모집 기간은 기존 값을 유지한다")
        void partialRecruitmentKeepsDates() {
            Study study = baseStudy();

            study.updateInfo(null, null, null, null, null, null, null, null, null, "새 주의사항", null);

            assertThat(study.getRecruitment().getPrecaution()).isEqualTo("새 주의사항");
            assertThat(study.getRecruitment().getStartDate()).isEqualTo(TODAY.minusDays(3));
            assertThat(study.getRecruitment().getEndDate()).isEqualTo(TODAY.minusDays(1));
        }

        @Test
        @DisplayName("isPublic을 false로 갱신할 수 있다")
        void updateIsPublic() {
            Study study = baseStudy();

            study.updateInfo(null, null, null, null, null, null, null, null, null, null, false);

            assertThat(study.getIsPublic()).isFalse();
        }
    }

    @Nested
    @DisplayName("addMember() / removeMember() 양방향 연관")
    class MemberAssociation {

        @Test
        @DisplayName("추가 시 학생 목록과 학생의 study 참조가 함께 설정된다")
        void addMemberSetsBothSides() {
            Study study = StudyFixture.recruiting();
            Member member = MemberFixture.regular(1L);
            Student student = Student.createStudent(member, null);

            study.addMember(student);

            assertThat(study.getStudents()).containsExactly(student);
            assertThat(student.getStudy()).isSameAs(study);
        }

        @Test
        @DisplayName("제거 시 학생 목록에서 빠지고 학생의 study 참조가 null이 된다")
        void removeMemberClearsBothSides() {
            Study study = StudyFixture.recruiting();
            Student student = Student.createStudent(MemberFixture.regular(1L), null);
            study.addMember(student);

            study.removeMember(student);

            assertThat(study.getStudents()).isEmpty();
            assertThat(student.getStudy()).isNull();
        }
    }

    @Nested
    @DisplayName("isGroupStudy() / 스케줄 null 처리")
    class NullSafety {

        @Test
        @DisplayName("isGroupStudy 필드가 null이면 false")
        void groupStudyNull_false() {
            assertThat(minimal(null, null, null, null).isGroupStudy()).isFalse();
        }

        @Test
        @DisplayName("isGroupStudy 필드가 true이면 true")
        void groupStudyTrue_true() {
            assertThat(minimal(true, null, null, null).isGroupStudy()).isTrue();
        }

        @Test
        @DisplayName("isGroupStudy 필드가 false이면 false")
        void groupStudyFalse_false() {
            assertThat(minimal(false, null, null, null).isGroupStudy()).isFalse();
        }

        @Test
        @DisplayName("scheduledDay가 null이면 스케줄 요일은 빈 목록이고 어떤 요일도 스케줄되지 않는다")
        void scheduledDayNull_empty() {
            Study study = minimal(null, null, null, null);

            assertThat(study.getScheduledDays()).isEmpty();
            assertThat(study.isScheduledAt(DayOfWeek.MONDAY)).isFalse();
        }
    }

    @Nested
    @DisplayName("LinearSolve 동기화 상태")
    class LinearSolveSyncState {

        @Test
        @DisplayName("새로 만든 스터디는 프로비저닝되지 않은 상태다")
        void freshStudyIsNotProvisioned() {
            Study study = minimal(null, null, null, null);

            assertThat(study.getLinearSolveStudyId()).isNull();
            assertThat(study.getMembersSyncedAt()).isNull();
            assertThat(study.isProvisionedToLinearSolve()).isFalse();
        }

        @Test
        @DisplayName("markProvisioned 로 LinearSolve 스터디 id 를 기록한다")
        void markProvisionedStoresId() {
            Study study = minimal(null, null, null, null);

            study.markProvisioned("018f2c1e-0000-7000-8000-000000000001");

            assertThat(study.getLinearSolveStudyId()).isEqualTo("018f2c1e-0000-7000-8000-000000000001");
            assertThat(study.isProvisionedToLinearSolve()).isTrue();
        }

        @Test
        @DisplayName("빈 문자열 id 는 프로비저닝된 것으로 보지 않는다")
        void blankIdIsNotProvisioned() {
            Study study = minimal(null, null, null, null);

            study.markProvisioned("   ");

            assertThat(study.isProvisionedToLinearSolve()).isFalse();
        }

        @Test
        @DisplayName("markMembersSynced 로 명단 동기화 시각을 기록한다")
        void markMembersSyncedStoresTimestamp() {
            Study study = minimal(null, null, null, null);
            OffsetDateTime syncedAt = OffsetDateTime.of(2026, 4, 1, 12, 0, 0, 0, ZoneOffset.UTC);

            study.markMembersSynced(syncedAt);

            assertThat(study.getMembersSyncedAt()).isEqualTo(syncedAt);
        }

        @Test
        @DisplayName("isPublicStudy 는 isPublic 이 true 일 때만 true — null 은 false 다")
        void isPublicStudyTreatsNullAsFalse() {
            assertThat(minimal(null, null, null, true).isPublicStudy()).isTrue();
            assertThat(minimal(null, null, null, false).isPublicStudy()).isFalse();
            assertThat(minimal(null, null, null, null).isPublicStudy()).isFalse();
        }
    }
}
