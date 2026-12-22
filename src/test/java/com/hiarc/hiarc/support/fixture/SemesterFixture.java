package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link Semester#createSemester} + 의도 메서드로 조립하고 id 만 리플렉션으로 부여. 실행 날짜와 무관하도록 상태는 직접 지정하고,
 * 모집 기간은 {@code LocalDate.now()} 상대값으로 생성
 */
public final class SemesterFixture {

    private SemesterFixture() {}

    public static Semester inProgress() {
        return inProgress(null);
    }

    public static Semester inProgress(Long id) {
        return base(id, ActiveStatus.IN_PROGRESS, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    /** 학기 시작일 비교가 필요한 테스트용으로 연도·구분을 지정한 진행중 학기 */
    public static Semester inProgress(Long id, int year, SemesterType type) {
        return base(id, year, type, ActiveStatus.IN_PROGRESS, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    /**
     * 생성 시각으로 학기를 다시 찾는 코드({@code SemesterQueryService.findSemesterFrom})를 거치는 테스트용. 연도를 고정하면
     * 그 학기 기간에만 통과하므로 오늘이 속한 학기로 생성. 날짜로 학기를 정하는 규칙은 {@code findSemesterFrom} 과 일치 필요
     */
    public static Semester inProgressForToday() {
        LocalDate today = LocalDate.now();
        int year = today.getMonthValue() < 3 ? today.getYear() - 1 : today.getYear();
        return inProgress(null, year, SemesterType.of(today.getMonthValue()));
    }

    public static Semester preparing() {
        return preparing(null);
    }

    public static Semester preparing(Long id) {
        return base(id, ActiveStatus.PREPARING, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    public static Semester closed() {
        return closed(null);
    }

    public static Semester closed(Long id) {
        return base(id, ActiveStatus.CLOSED, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    public static Semester recruitingNow() {
        return recruitingNow(null);
    }

    public static Semester recruitingNow(Long id) {
        DateRange recruitingRange =
                new DateRange(LocalDate.now().minusDays(1), LocalDate.now().plusDays(7));
        return base(id, ActiveStatus.RECRUITING, SemesterRecruitment.createSemesterRecruitment(recruitingRange));
    }

    public static Semester recruitingNow(Long id, int year, SemesterType type) {
        DateRange recruitingRange =
                new DateRange(LocalDate.now().minusDays(1), LocalDate.now().plusDays(7));
        return base(
                id,
                year,
                type,
                ActiveStatus.RECRUITING,
                SemesterRecruitment.createSemesterRecruitment(recruitingRange));
    }

    private static Semester base(Long id, ActiveStatus status, SemesterRecruitment recruitment) {
        return base(id, 2025, SemesterType.FIRST, status, recruitment);
    }

    private static Semester base(
            Long id, int year, SemesterType type, ActiveStatus status, SemesterRecruitment recruitment) {
        Semester semester = Semester.createSemester(year, type);
        semester.update(year, type, status);
        semester.updateRecruitment(recruitment);
        if (id != null) {
            ReflectionTestUtils.setField(semester, "id", id);
        }
        return semester;
    }
}
