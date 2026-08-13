package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.domain.study.domain.StudyRecruitment;
import java.time.LocalDate;
import java.time.LocalTime;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Study 테스트 픽스처.
 *
 * <p>Study 는 public 생성 경로가 없으므로 {@link Study#createStudy} 팩토리로 생성하고, DB 생성 값인 id 가 필요한 경우에만 리플렉션으로
 * 부여한다(픽스처 계약). {@code getStudyStatus()} 5분기를 상대 날짜로 재현하기 위해 모집·스터디 기간을 전부 {@code LocalDate.now()} 기준
 * 상대값으로 생성한다.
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
        return base(false, null, null);
    }

    /** PRE_OPEN — 공개, 모집 시작 전. */
    public static Study preOpen() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().plusDays(7), LocalDate.now().plusDays(14)),
                new DateRange(LocalDate.now().plusDays(21), LocalDate.now().plusDays(60)));
    }

    /** RECRUITING — 공개, 모집 진행중. */
    public static Study recruiting() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(1), LocalDate.now().plusDays(7)),
                new DateRange(LocalDate.now().plusDays(8), LocalDate.now().plusDays(60)));
    }

    /** IN_PROGRESS — 공개, 모집 종료, 스터디 진행중. */
    public static Study inProgress() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(14), LocalDate.now().minusDays(3)),
                new DateRange(LocalDate.now().minusDays(2), LocalDate.now().plusDays(30)));
    }

    /** CLOSED — 공개, 모집 종료, 스터디 종료. */
    public static Study closed() {
        return base(
                true,
                new StudyRecruitment(
                        "주의사항", LocalDate.now().minusDays(30), LocalDate.now().minusDays(20)),
                new DateRange(LocalDate.now().minusDays(15), LocalDate.now().minusDays(1)));
    }

    /** 지정 강사의 최소 구성 스터디. */
    public static Study withInstructor(Member instructor) {
        return Study.createStudy("테스트 스터디", instructor, false, null, null, null, null, null, null, null, null, null);
    }

    /** 지정 강사·학기의 최소 구성 스터디. */
    public static Study withInstructorAndSemester(Member instructor, Semester semester) {
        return Study.createStudy(
                "테스트 스터디", instructor, false, semester, null, null, null, null, null, null, null, null);
    }

    /** 지정 id의 최소 구성 스터디 (id는 리플렉션 부여). */
    public static Study withId(Long id) {
        Study study = withInstructor(MemberFixture.instructor());
        ReflectionTestUtils.setField(study, "id", id);
        return study;
    }

    /** 지정 id·강사의 <b>공개</b> 스터디 — LinearSolve 프로비저닝 대상(D28)이다. 아직 프로비저닝되지는 않았다. */
    public static Study publicWithId(Long id, Member instructor) {
        Study study = Study.createStudy(
                "테스트 스터디",
                instructor,
                false,
                SemesterFixture.inProgress(),
                null,
                null,
                null,
                null,
                null,
                "소개",
                null,
                true);
        ReflectionTestUtils.setField(study, "id", id);
        return study;
    }

    /** 이미 프로비저닝을 마친 공개 스터디 — 공지 동기화 대상 판정(§3.5-④)을 넘긴 상태다. */
    public static Study provisioned(Long id, Member instructor, String linearSolveStudyId) {
        Study study = publicWithId(id, instructor);
        study.markProvisioned(linearSolveStudyId);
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
