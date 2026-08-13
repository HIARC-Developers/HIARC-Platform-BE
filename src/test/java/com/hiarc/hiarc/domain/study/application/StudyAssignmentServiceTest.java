package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.study.dao.LectureRepository;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Lecture;
import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.boj.dto.BojAssignmentScoreboardDto;
import com.hiarc.hiarc.global.boj.dto.BojScoreboardResponseDto;
import com.hiarc.hiarc.global.boj.dto.ScoreboardUserDto;
import com.hiarc.hiarc.support.fixture.AssignmentFixture;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link StudyAssignmentService} <b>특성화 테스트</b>.
 *
 * <p><b>목적은 결함을 고치는 것이 아니라 현 동작을 있는 그대로 못박는 것이다.</b> 이 채점 경로는 지금까지 테스트가 한 줄도 없었고, LinearSolve
 * 스코어보드 도입 이슈가 이 경로를 <b>통째로 교체</b>한다. 교체가 동작을 바꿨는지 판별하려면 교체 전 동작이 먼저 기록돼 있어야 한다.
 *
 * <p>따라서 아래 테스트는 "이게 옳다" 가 아니라 <b>"지금은 이렇게 동작한다"</b> 를 기술한다. 알려진 결함도 결함째로 고정한다.
 *
 * <h2>알려진 결함 (여기서 고치지 않는다)</h2>
 *
 * <ul>
 *   <li><b>NPE</b> — required 에는 있고 practice 에는 없는 핸들이면 {@code practiceScoreboard.users().get(handle)} 이
 *       null 인 채 역참조된다. 호출부가 {@code @Async} 라 예외가 조용히 삼켜진다. → {@link KnownDefects}
 *   <li><b>과제 영구 잠김</b> — 채점 1회 후 {@code lockUpdate()} 를 걸지만 {@code openForUpdate()} 를 호출하는 코드가 어디에도
 *       없다. → {@link #locksAssignmentPermanently()}
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StudyAssignmentService — 채점 경로 특성화")
class StudyAssignmentServiceTest {

    private static final Long STUDY_ID = 1L;
    private static final Integer ROUND = 1;
    private static final String HANDLE = "hong_handle";

    /** 필수 문제 수. 이 값과 학생의 solvedCount 가 <b>정확히 같아야</b> 완료로 친다. */
    private static final int TOTAL_REQUIRED = 3;

    private static final int MIN_PRACTICE = 2;

    @Mock
    private StudyRepository studyRepository;

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private LectureRepository lectureRepository;

    @InjectMocks
    private StudyAssignmentService studyAssignmentService;

    // ── 픽스처 ────────────────────────────────────────────────────────────

    private Study study;
    private Lecture lecture;
    private Assignment assignment;

    private Study study() {
        if (study == null) {
            study = StudyFixture.withId(STUDY_ID);
        }
        return study;
    }

    /** 채점 대상 학생 하나 — 지정 핸들을 가진 회원 소속. */
    private Student student(String handle) {
        Member member = MemberFixture.regular(10L, handle);
        return Student.createStudent(member, study());
    }

    private Assignment assignment() {
        if (assignment == null) {
            assignment = AssignmentFixture.create(MIN_PRACTICE);
        }
        return assignment;
    }

    /** {@code lecture.getAssignment()} 가 non-null 이어야 마지막 {@code lockUpdate()} 가 성립한다. */
    private Lecture lecture() {
        if (lecture == null) {
            lecture = Lecture.create(ROUND, true, "1회차", LocalDateTime.now(), LocalDateTime.now(), study());
            lecture.updateAssignment(assignment());
        }
        return lecture;
    }

    private static BojScoreboardResponseDto scoreboard(int totalProblems, Map<String, Integer> handleToSolvedCount) {
        Map<String, ScoreboardUserDto> users = new LinkedHashMap<>();
        handleToSolvedCount.forEach((handle, count) -> users.put(handle, new ScoreboardUserDto(List.of(), count)));
        return new BojScoreboardResponseDto(totalProblems, List.of(), users);
    }

    private static BojAssignmentScoreboardDto scoreboards(
            Map<String, Integer> requiredSolved, Map<String, Integer> practiceSolved) {
        return new BojAssignmentScoreboardDto(
                scoreboard(TOTAL_REQUIRED, requiredSolved), scoreboard(0, practiceSolved));
    }

    /** 채점에 필요한 최소 스텁 — 학생 목록만 케이스별로 바꾼다. */
    private void givenStudents(Student... students) {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study()));
        when(studentRepository.findAllByStudy(study())).thenReturn(List.of(students));
        when(lectureRepository.findByStudyAndRound(study(), ROUND)).thenReturn(Optional.of(lecture()));
    }

    private void run(BojAssignmentScoreboardDto scoreboards) {
        studyAssignmentService.updateAssignmentStatus(ROUND, assignment(), study(), scoreboards);
    }

    // ── ① 완료 처리 ───────────────────────────────────────────────────────

    @Test
    @DisplayName("필수를 전부 풀고 연습이 minProblemCount 이상이면 과제 완료로 표시된다")
    void marksCompleted_whenRequiredAllSolvedAndPracticeMeetsMinimum() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(scoreboards(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE)));

        assertThat(student.getAssignment().isActive(ROUND)).isTrue();
    }

    @Test
    @DisplayName("연습을 minProblemCount 보다 많이 풀어도 완료다 (>= 비교)")
    void marksCompleted_whenPracticeExceedsMinimum() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(scoreboards(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE + 5)));

        assertThat(student.getAssignment().isActive(ROUND)).isTrue();
    }

    // ── ② 미달 ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("필수가 하나라도 모자라면 상태가 바뀌지 않는다")
    void leavesUnchanged_whenRequiredIsShort() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(scoreboards(Map.of(HANDLE, TOTAL_REQUIRED - 1), Map.of(HANDLE, MIN_PRACTICE)));

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
    }

    @Test
    @DisplayName("연습이 minProblemCount 에 못 미치면 상태가 바뀌지 않는다")
    void leavesUnchanged_whenPracticeIsShort() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(scoreboards(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE - 1)));

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
    }

    /**
     * 현 동작: 완료 판정은 {@code ==} 비교다.
     *
     * <p>스코어보드가 필수 문제 수보다 <b>많이</b> 푼 것으로 보고하면(그룹에 문제가 추가된 뒤 등) 완료로 쳐주지 않는다. 의도된 설계인지 확인되지
     * 않았으나, 교체 시 이 분기가 사라지면 동작이 달라지므로 기록해 둔다.
     */
    @Test
    @DisplayName("필수를 totalProblems 보다 많이 푼 것으로 집계되면 완료가 아니다 (== 비교의 현 동작)")
    void leavesUnchanged_whenRequiredCountExceedsTotal() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(scoreboards(Map.of(HANDLE, TOTAL_REQUIRED + 1), Map.of(HANDLE, MIN_PRACTICE)));

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
    }

    // ── ③④ 매칭 실패 ──────────────────────────────────────────────────────

    @Test
    @DisplayName("required 스코어보드에 핸들이 없는 학생은 예외 없이 건너뛴다")
    void skipsStudent_whenHandleAbsentFromRequiredScoreboard() {
        Student student = student(HANDLE);
        givenStudents(student);

        assertThatCode(() -> run(scoreboards(Map.of("someone_else", TOTAL_REQUIRED), Map.of("someone_else", 9))))
                .doesNotThrowAnyException();

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
    }

    /**
     * <b>현 동작: 핸들 매칭이 대소문자를 구분한다.</b>
     *
     * <p>맵 키 정확 일치(`users().containsKey(handle)`)라 대소문자가 어긋나면 그냥 건너뛴다 — 조용한 채점 누락이다. 회원 조회는 이미
     * {@code findByLinearSolveHandleIgnoreCase} 로 일원화했지만 <b>이 경로만 정확 일치로 남아 있다.</b>
     *
     * <p>스코어보드 교체 이슈가 정규화 매칭으로 바꿀 지점이다. 바뀌면 이 테스트가 깨지고, 그것이 <b>의도된 동작 변경</b>의 신호가 된다.
     */
    @Test
    @DisplayName("핸들 대소문자가 다르면 매칭되지 않아 건너뛴다 (교체 시 바뀔 지점)")
    void skipsStudent_whenHandleCaseDiffers() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(scoreboards(Map.of(HANDLE.toUpperCase(), TOTAL_REQUIRED), Map.of(HANDLE.toUpperCase(), MIN_PRACTICE)));

        assertThat(student.getAssignment().isActive(ROUND))
                .as("현재는 대소문자가 다르면 채점되지 않는다")
                .isFalse();
    }

    @Test
    @DisplayName("학생이 없어도 예외 없이 끝난다")
    void completesWithoutStudents() {
        givenStudents();

        assertThatCode(() -> run(scoreboards(Map.of(), Map.of()))).doesNotThrowAnyException();
    }

    // ── ⑤ 잠금 ────────────────────────────────────────────────────────────

    /**
     * 현 동작: 채점이 끝나면 과제가 잠기고 <b>다시 열리지 않는다.</b>
     *
     * <p>{@code Assignment.openForUpdate()} 를 호출하는 코드가 프로덕션 어디에도 없다. 즉 한 번 채점하면 그 회차 과제는 영구히 수정
     * 불가다. 결함으로 보이나 이 이슈에서 고치지 않는다 — 교체 이슈로 인계한다.
     */
    @Test
    @DisplayName("채점 후 과제가 잠긴다 — 그리고 다시 열리지 않는다(영구 잠김)")
    void locksAssignmentPermanently() {
        Student student = student(HANDLE);
        givenStudents(student);
        assertThat(lecture().getAssignment().isUpdatable()).as("채점 전에는 수정 가능").isTrue();

        run(scoreboards(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE)));

        assertThat(lecture().getAssignment().isUpdatable()).isFalse();
    }

    @Test
    @DisplayName("완료 조건을 못 채워도 과제는 잠긴다")
    void locksAssignment_evenWhenNobodyCompleted() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(scoreboards(Map.of(HANDLE, 0), Map.of(HANDLE, 0)));

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
        assertThat(lecture().getAssignment().isUpdatable()).isFalse();
    }

    // ── ⑥ 알려진 결함 ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("알려진 결함 — 교체 이슈로 인계")
    class KnownDefects {

        /**
         * <b>이 테스트는 지금 실패한다. 그래서 비활성이다.</b>
         *
         * <p>기술하는 것은 <b>고쳐진 뒤의 동작</b>이다 — required 에는 있는데 practice 에는 없는 핸들이면, 지금은
         * {@code practiceScoreboard.users().get(handle)} 이 null 인 채 {@code .solvedCount()} 로 역참조돼
         * <b>NPE</b> 가 난다({@code StudyAssignmentService} 의 practice 조회에는 required 와 달리
         * {@code containsKey} 검사가 없다).
         *
         * <p>호출부가 {@code @Async} 라 이 예외는 <b>아무 로그도 없이 삼켜지고</b>, 그 학생 이후의 학생들은 채점되지 않은 채 과제만
         * 잠긴다 — 가장 나쁜 형태의 조용한 실패다.
         *
         * <p><b>교체 이슈에서 이 케이스를 고친 뒤 {@code @Disabled} 를 제거할 것.</b> 그때 이 테스트가 통과하면 수정이 끝난 것이다.
         */
        @Test
        @Disabled("이슈 3에서 수정 — required 에 있고 practice 에 없는 핸들이면 NPE. 고쳐진 뒤 이 애너테이션을 제거한다")
        @DisplayName("practice 스코어보드에 없는 핸들이어도 NPE 없이 건너뛴다")
        void shouldSkipInsteadOfThrowing_whenHandleAbsentFromPracticeScoreboard() {
            Student student = student(HANDLE);
            givenStudents(student);

            assertThatCode(() -> run(scoreboards(Map.of(HANDLE, TOTAL_REQUIRED), Map.of())))
                    .doesNotThrowAnyException();

            assertThat(student.getAssignment().isActive(ROUND)).isFalse();
        }
    }
}
