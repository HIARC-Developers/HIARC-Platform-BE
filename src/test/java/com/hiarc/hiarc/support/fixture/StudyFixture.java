package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link Study#createStudy} 로 생성하고 id 는 필요할 때만 리플렉션으로 부여. {@code getStudyStatus()} 5분기를
 * 실행 날짜와 무관하게 재현하도록 모집·스터디 기간은 {@code LocalDate.now()} 상대값 사용
 */
public final class StudyFixture {

    private StudyFixture() {}

    /** PREPARING: 비공개 */
    public static Study preparing() {
        return base(false, null, null);
    }

    /** PRE_OPEN: 공개, 모집 시작 전 */
    public static Study preOpen() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().plusDays(7), LocalDate.now().plusDays(14)),
                new DateRange(LocalDate.now().plusDays(21), LocalDate.now().plusDays(60)));
    }

    /** RECRUITING: 공개, 모집 진행중 */
    public static Study recruiting() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(1), LocalDate.now().plusDays(7)),
                new DateRange(LocalDate.now().plusDays(8), LocalDate.now().plusDays(60)));
    }

    /** IN_PROGRESS: 공개, 모집 종료, 스터디 진행중 */
    public static Study inProgress() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(14), LocalDate.now().minusDays(3)),
                new DateRange(LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)));
    }

    /** CLOSED: 공개, 모집 종료, 스터디 종료 */
    public static Study closed() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(30), LocalDate.now().minusDays(20)),
                new DateRange(LocalDate.now().minusDays(15), LocalDate.now().minusDays(1)));
    }

    public static Study withInstructor(MemberV3 instructor) {
        return Study.createStudy("테스트 스터디", instructor, false, null, null, null, null, null, null, null, null, null);
    }

    public static Study withInstructorAndSemester(MemberV3 instructor, Semester semester) {
        return Study.createStudy(
                "테스트 스터디", instructor, false, semester, null, null, null, null, null, null, null, null);
    }

    public static Study withId(Long id) {
        Study study = withInstructor(MemberFixture.instructor());
        ReflectionTestUtils.setField(study, "id", id);
        return study;
    }

    private static Study base(Boolean isPublic, StudyRecruitment recruitment, DateRange dateRange) {
        return Study.createStudy(
                "테스트 스터디",
                MemberFixture.instructor(),
                false,
                SemesterFixture.inProgress(),
                dateRange,
                null,
                LocalTime.of(19, 0),
                false,
                "Java",
                "소개",
                recruitment,
                isPublic);
    }
}
