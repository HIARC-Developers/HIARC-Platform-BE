package com.hiarc.hiarc.domain.study.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.study.domain.vo.ScheduledDay;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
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
            MemberV3 member = MemberFixture.regular(1L);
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
    @DisplayName("isInstructedBy")
    class IsInstructedBy {

        @Test
        @DisplayName("강사와 회원 번호가 같으면 다른 인스턴스여도 강사다")
        void sameIdDifferentInstance() {
            Study study = StudyFixture.withInstructor(MemberFixture.instructor(7L));

            assertThat(study.isInstructedBy(MemberFixture.instructor(7L))).isTrue();
            assertThat(study.isInstructedBy(MemberFixture.instructor(8L))).isFalse();
        }

        @Test
        @DisplayName("전환 전 스터디(새 강사 없음)는 누구의 스터디도 아니다")
        void legacyStudyHasNoInstructor() {
            Study study = StudyFixture.withInstructor(null);

            assertThat(study.isInstructedBy(MemberFixture.instructor(7L))).isFalse();
            assertThat(study.isInstructedBy(null)).isFalse();
            assertThat(study.displayInstructor().memberId()).isNull();
        }
    }
}
