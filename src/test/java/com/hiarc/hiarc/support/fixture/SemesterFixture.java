package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Semester 테스트 픽스처.
 *
 * <p>Semester 는 public 생성 경로가 없으므로 {@link Semester#createSemester} + 의도 메서드(update/updateRecruitment)로
 * 조립하고, DB 생성 값인 id 만 리플렉션으로 부여한다(픽스처 계약). 상태는 날짜 파생값 대신 항상 명시적으로 지정해 시간 독립적으로 만든다. 모집 기간이 필요한
 * 픽스처는 {@code LocalDate.now()} 상대값으로 생성한다.
 */
public final class SemesterFixture {

    private SemesterFixture() {}

    /** 진행중 학기. */
    public static Semester inProgress() {
        return inProgress(null);
    }

    public static Semester inProgress(Long id) {
        return base(id, ActiveStatus.IN_PROGRESS, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    /** 진행중 학기 — 학기 연도·구분 지정. 학기 시작일 비교가 필요한 테스트용. */
    public static Semester inProgress(Long id, int year, SemesterType type) {
        return base(id, year, type, ActiveStatus.IN_PROGRESS, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    /** 준비중 학기. */
    public static Semester preparing() {
        return preparing(null);
    }

    public static Semester preparing(Long id) {
        return base(id, ActiveStatus.PREPARING, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    /** 종료된 학기. */
    public static Semester closed() {
        return closed(null);
    }

    public static Semester closed(Long id) {
        return base(id, ActiveStatus.CLOSED, SemesterRecruitment.createEmptySemesterRecruitment());
    }

    /** 현재 모집중인 학기 (모집 기간 = 어제~일주일 뒤). */
    public static Semester recruitingNow() {
        return recruitingNow(null);
    }

    public static Semester recruitingNow(Long id) {
        DateRange recruitingRange =
                new DateRange(LocalDate.now().minusDays(1), LocalDate.now().plusDays(7));
        return base(id, ActiveStatus.RECRUITING, SemesterRecruitment.createSemesterRecruitment(recruitingRange));
    }

    /** 현재 모집중인 학기 — 학기 연도·구분 지정 (모집 기간 = 어제~일주일 뒤). */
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
