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
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardUser;
import com.hiarc.hiarc.support.fixture.AssignmentFixture;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link StudyAssignmentService} 테스트.
 *
 * <p>원래는 <b>특성화 테스트</b>였다 — 교체 전 동작을 있는 그대로 못박아, LinearSolve 스코어보드 도입이 무엇을 바꿨는지 드러내는 것이 목적이었다. 그
 * 교체가 이 커밋이다. 판정 로직(필수 전량 + 선택 {@code minProblemCount} 이상)은 그대로 살아 있으므로 대부분의 케이스는 손대지 않았고, <b>의도적으로
 * 바꾼 두 곳</b>만 기대값이 달라졌다.
 *
 * <h2>의도적으로 바뀐 동작</h2>
 *
 * <ul>
 *   <li><b>핸들 대소문자</b> — 예전엔 맵 키 정확 일치라 대소문자가 어긋나면 조용히 누락됐다. 이제 소문자 정규화 맵으로 매칭한다. →
 *       {@link #matchesStudent_whenHandleCaseDiffers()}
 *   <li><b>NPE</b> — required 에는 있고 practice 에는 없는 핸들이면 null 을 역참조해 NPE 가 났다. 이제 선택 과제 미참여를 0문제로 본다. →
 *       {@link FixedDefects}
 * </ul>
 *
 * <p>남은 결함 <b>과제 영구 잠김</b>({@link #locksAssignmentPermanently()})은 M2-1 이 다룬다 — 잠금은 여기 있지만 해제는 과제 재등록
 * 경로의 일이다.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StudyAssignmentService — LinearSolve 스코어보드 채점")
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

    private static ScoreboardResponse scoreboard(int totalProblems, Map<String, Integer> handleToSolvedCount) {
        Map<String, ScoreboardUser> users = new LinkedHashMap<>();
        handleToSolvedCount.forEach((handle, count) -> users.put(handle, new ScoreboardUser(List.of(), count)));
        return new ScoreboardResponse("assignment-id", totalProblems, List.of(), users, OffsetDateTime.now());
    }

    private static ScoreboardResponse requiredScoreboard(Map<String, Integer> solvedByHandle) {
        return scoreboard(TOTAL_REQUIRED, solvedByHandle);
    }

    private static ScoreboardResponse practiceScoreboard(Map<String, Integer> solvedByHandle) {
        return scoreboard(0, solvedByHandle);
    }

    /** 채점에 필요한 최소 스텁 — 학생 목록만 케이스별로 바꾼다. */
    private void givenStudents(Student... students) {
        when(studyRepository.findById(STUDY_ID)).thenReturn(Optional.of(study()));
        when(studentRepository.findAllByStudy(study())).thenReturn(List.of(students));
        when(lectureRepository.findByStudyAndRound(study(), ROUND)).thenReturn(Optional.of(lecture()));
    }

    private void run(Map<String, Integer> requiredSolved, Map<String, Integer> practiceSolved) {
        studyAssignmentService.updateAssignmentStatus(
                ROUND, assignment(), study(), requiredScoreboard(requiredSolved), practiceScoreboard(practiceSolved));
    }

    // ── ① 완료 처리 ───────────────────────────────────────────────────────

    @Test
    @DisplayName("필수를 전부 풀고 연습이 minProblemCount 이상이면 과제 완료로 표시된다")
    void marksCompleted_whenRequiredAllSolvedAndPracticeMeetsMinimum() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE));

        assertThat(student.getAssignment().isActive(ROUND)).isTrue();
    }

    @Test
    @DisplayName("연습을 minProblemCount 보다 많이 풀어도 완료다 (>= 비교)")
    void marksCompleted_whenPracticeExceedsMinimum() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE + 5));

        assertThat(student.getAssignment().isActive(ROUND)).isTrue();
    }

    // ── ② 미달 ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("필수가 하나라도 모자라면 상태가 바뀌지 않는다")
    void leavesUnchanged_whenRequiredIsShort() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(Map.of(HANDLE, TOTAL_REQUIRED - 1), Map.of(HANDLE, MIN_PRACTICE));

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
    }

    @Test
    @DisplayName("연습이 minProblemCount 에 못 미치면 상태가 바뀌지 않는다")
    void leavesUnchanged_whenPracticeIsShort() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE - 1));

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

        run(Map.of(HANDLE, TOTAL_REQUIRED + 1), Map.of(HANDLE, MIN_PRACTICE));

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
    }

    // ── ③④ 매칭 실패 ──────────────────────────────────────────────────────

    @Test
    @DisplayName("required 스코어보드에 핸들이 없는 학생은 예외 없이 건너뛴다")
    void skipsStudent_whenHandleAbsentFromRequiredScoreboard() {
        Student student = student(HANDLE);
        givenStudents(student);

        assertThatCode(() -> run(Map.of("someone_else", TOTAL_REQUIRED), Map.of("someone_else", 9)))
                .doesNotThrowAnyException();

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
    }

    /**
     * <b>기대값이 뒤집힌 케이스다 — 예전에는 "건너뜀"이 정답이었다.</b>
     *
     * <p>예전 구현은 맵 키 정확 일치({@code users().containsKey(handle)})라, 스코어보드가 준 핸들과 우리 DB 의 핸들이 대소문자만 달라도 그냥
     * 건너뛰었다. 예외도 로그도 없이 그 학생만 채점에서 빠지는, 알아채기 가장 어려운 형태의 누락이다.
     *
     * <p>LinearSolve 는 조회를 대소문자 무관으로 받고 <b>응답에는 정규화된 핸들</b>을 준다(명세 §4.3). 회원 조회도 이미
     * {@code findByLinearSolveHandleIgnoreCase} 로 일원화돼 있다. 그래서 이 경로도 소문자 정규화 맵으로 축을 맞췄다 — 이제 대소문자가 달라도
     * 정상 채점된다.
     */
    @Test
    @DisplayName("핸들 대소문자가 달라도 정규화되어 매칭된다")
    void matchesStudent_whenHandleCaseDiffers() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(Map.of(HANDLE.toUpperCase(), TOTAL_REQUIRED), Map.of(HANDLE.toUpperCase(), MIN_PRACTICE));

        assertThat(student.getAssignment().isActive(ROUND))
                .as("LinearSolve 는 정규화된 핸들을 돌려주므로 대소문자로 갈리면 안 된다")
                .isTrue();
    }

    @Test
    @DisplayName("학생이 없어도 예외 없이 끝난다")
    void completesWithoutStudents() {
        givenStudents();

        assertThatCode(() -> run(Map.of(), Map.of())).doesNotThrowAnyException();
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

        run(Map.of(HANDLE, TOTAL_REQUIRED), Map.of(HANDLE, MIN_PRACTICE));

        assertThat(lecture().getAssignment().isUpdatable()).isFalse();
    }

    @Test
    @DisplayName("완료 조건을 못 채워도 과제는 잠긴다")
    void locksAssignment_evenWhenNobodyCompleted() {
        Student student = student(HANDLE);
        givenStudents(student);

        run(Map.of(HANDLE, 0), Map.of(HANDLE, 0));

        assertThat(student.getAssignment().isActive(ROUND)).isFalse();
        assertThat(lecture().getAssignment().isUpdatable()).isFalse();
    }

    // ── ⑥ 고쳐진 결함 ─────────────────────────────────────────────────────

    @Nested
    @DisplayName("고쳐진 결함 — 선택 과제 미참여")
    class FixedDefects {

        /**
         * <b>이슈 1이 {@code @Disabled} 로 남겨 둔 케이스다. 이 커밋에서 활성화됐다.</b>
         *
         * <p>예전에는 required 에는 있는데 practice 에는 없는 핸들이면 {@code practiceScoreboard.users().get(handle)} 이
         * null 인 채 {@code .solvedCount()} 로 역참조돼 <b>NPE</b> 가 났다 — required 쪽에만 {@code containsKey} 검사가
         * 있었다. 호출부가 {@code @Async} 라 그 예외는 아무 로그도 없이 삼켜지고, 그 학생 이후의 학생들은 채점되지 않은 채 과제만 잠겼다.
         *
         * <p>이제 선택 과제 스코어보드에 없으면 <b>0문제로 본다</b>(참여하지 않았다 = 0개 풀었다). 필수 과제 쪽에 없으면 예전처럼 건너뛴다 — 그건
         * 스터디에는 있으나 과제에 참여하지 않은 학생이다.
         */
        @Test
        @DisplayName("practice 스코어보드에 없는 핸들은 0문제로 보고 NPE 없이 진행한다")
        void treatsAbsenceFromPracticeScoreboardAsZeroSolved() {
            Student student = student(HANDLE);
            givenStudents(student);

            assertThatCode(() -> run(Map.of(HANDLE, TOTAL_REQUIRED), Map.of())).doesNotThrowAnyException();

            assertThat(student.getAssignment().isActive(ROUND))
                    .as("선택 과제 0문제라 minProblemCount 를 못 채운다 — 완료가 아니다")
                    .isFalse();
        }

        @Test
        @DisplayName("minProblemCount 가 0이면 선택 과제 미참여여도 완료된다")
        void completesWithoutPractice_whenNoPracticeRequired() {
            Student student = student(HANDLE);
            assignment = AssignmentFixture.create(0);
            givenStudents(student);

            run(Map.of(HANDLE, TOTAL_REQUIRED), Map.of());

            assertThat(student.getAssignment().isActive(ROUND)).isTrue();
        }
    }
}
