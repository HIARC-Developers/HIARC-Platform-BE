package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterRecruitment;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import java.time.LocalDate;

/**
 * Semester 테스트 픽스처.
 *
 * <p>Semester 는 클래스 레벨 public {@code @Builder}(id 포함)를 노출한다. 모집 기간이 필요한 픽스처는 {@code LocalDate.now()} 상대값으로
 * 생성한다(픽스처 계약).
 */
public final class SemesterFixture {

    private SemesterFixture() {}

    /** 진행중 학기. */
    public static Semester inProgress() {
        return inProgress(null);
    }

    public static Semester inProgress(Long id) {
        return baseBuilder(id, ActiveStatus.IN_PROGRESS).build();
    }

    /** 준비중 학기. */
    public static Semester preparing() {
        return preparing(null);
    }

    public static Semester preparing(Long id) {
        return baseBuilder(id, ActiveStatus.PREPARING).build();
    }

    /** 종료된 학기. */
    public static Semester closed() {
        return closed(null);
    }

    public static Semester closed(Long id) {
        return baseBuilder(id, ActiveStatus.CLOSED).build();
    }

    /** 현재 모집중인 학기 (모집 기간 = 어제~일주일 뒤). */
    public static Semester recruitingNow() {
        return recruitingNow(null);
    }

    public static Semester recruitingNow(Long id) {
        DateRange recruitingRange =
                new DateRange(LocalDate.now().minusDays(1), LocalDate.now().plusDays(7));
        SemesterRecruitment recruitment = SemesterRecruitment.createSemesterRecruitment(recruitingRange);
        return baseBuilder(id, ActiveStatus.RECRUITING).recruitment(recruitment).build();
    }

    private static Semester.SemesterBuilder baseBuilder(Long id, ActiveStatus status) {
        return Semester.builder()
                .id(id)
                .semesterYear(2025)
                .semesterType(SemesterType.FIRST)
                .semesterStatus(status)
                .recruitment(SemesterRecruitment.createEmptySemesterRecruitment());
    }
}
