package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Study 테스트 픽스처.
 *
 * <p>Study 는 클래스 레벨 public {@code @Builder}(id 포함)를 노출한다. {@code getStudyStatus()} 5분기를 상대 날짜로 재현하기 위해
 * 모집·스터디 기간을 전부 {@code LocalDate.now()} 기준 상대값으로 생성한다(픽스처 계약).
 *
 * <ul>
 *   <li>PREPARING: {@code isPublic == false}
 *   <li>PRE_OPEN: 공개 + 모집 시작 전 (모집 시작 = 일주일 뒤)
 *   <li>RECRUITING: 공개 + 모집 진행중 (어제~일주일 뒤)
 *   <li>IN_PROGRESS: 공개 + 모집 종료 + 스터디 진행중 (스터디 종료일 미래)
 *   <li>CLOSED: 공개 + 모집 종료 + 스터디 종료 (스터디 종료일 과거)
 * </ul>
 */
public final class StudyFixture {

    private StudyFixture() {}

    /** PREPARING — 비공개. */
    public static Study preparing() {
        return baseBuilder(null).isPublic(false).build();
    }

    /** PRE_OPEN — 공개, 모집 시작 전. */
    public static Study preOpen() {
        return baseBuilder(null)
                .isPublic(true)
                .recruitment(new StudyRecruitment(
                        "주의사항", LocalDate.now().plusDays(7), LocalDate.now().plusDays(14)))
                .dateRange(new DateRange(
                        LocalDate.now().plusDays(21), LocalDate.now().plusDays(60)))
                .build();
    }

    /** RECRUITING — 공개, 모집 진행중. */
    public static Study recruiting() {
        return baseBuilder(null)
                .isPublic(true)
                .recruitment(new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(1), LocalDate.now().plusDays(7)))
                .dateRange(new DateRange(
                        LocalDate.now().plusDays(8), LocalDate.now().plusDays(60)))
                .build();
    }

    /** IN_PROGRESS — 공개, 모집 종료, 스터디 진행중. */
    public static Study inProgress() {
        return baseBuilder(null)
                .isPublic(true)
                .recruitment(new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(14), LocalDate.now().minusDays(3)))
                .dateRange(new DateRange(
                        LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)))
                .build();
    }

    /** CLOSED — 공개, 모집 종료, 스터디 종료. */
    public static Study closed() {
        return baseBuilder(null)
                .isPublic(true)
                .recruitment(new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(30), LocalDate.now().minusDays(20)))
                .dateRange(new DateRange(
                        LocalDate.now().minusDays(15), LocalDate.now().minusDays(1)))
                .build();
    }

    private static Study.StudyBuilder baseBuilder(Long id) {
        Member instructor = MemberFixture.instructor();
        Semester semester = SemesterFixture.inProgress();
        return Study.builder()
                .id(id)
                .name("테스트 스터디")
                .instructor(instructor)
                .isGroupStudy(false)
                .semester(semester)
                .startTime(LocalTime.of(19, 0))
                .isOnline(false)
                .lang("Java")
                .introduction("소개");
    }
}
