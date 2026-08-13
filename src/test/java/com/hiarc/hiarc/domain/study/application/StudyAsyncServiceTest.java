package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import com.hiarc.hiarc.support.fixture.AssignmentFixture;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.lang.reflect.Method;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.annotation.Async;

/**
 * {@link StudyAsyncService} 위임 계약 테스트.
 *
 * <p>이 클래스가 하는 일은 위임 하나뿐이다 — 과제의 두 <b>과제 ID</b> 로 스코어보드를 각각 조회하고, 받은 두 응답을 채점에 넘긴다. 예전에는 두 <b>URL</b>
 * 을 BOJ 스크래핑에 넘겼다.
 *
 * <p>특히 <b>인자 순서</b>를 고정한다. 두 조회는 인자 타입이 같은 {@code String} 이라, 뒤바뀌어도 컴파일은 되고 예외도 나지 않는다. 대신 필수/선택 채점이
 * 통째로 뒤집힌다 — 컴파일러가 잡아 주지 못하는 종류의 사고라 테스트로 막는다.
 *
 * <p><b>동기 실행 방식에 대하여.</b> {@code @Async} 는 Spring 프록시가 가로챌 때만 동작한다. 이 테스트는 프록시 없이 대상 객체의 메서드를 <b>직접
 * 호출</b>하므로 자연히 동기 실행되고, 별도 executor 설정이 필요 없다. 통합 테스트 쪽에서는 {@code app.async.enabled=false} +
 * {@link com.hiarc.hiarc.support.TestSyncExecutorConfig}(SyncTaskExecutor) 조합이 같은 결정성을 만들어 준다 — 두 경로 모두 비동기
 * 타이밍에 의존하지 않는다.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StudyAsyncService — 스코어보드 조회→채점 위임 계약")
class StudyAsyncServiceTest {

    private static final Integer ROUND = 3;
    private static final String REQUIRED_ID = AssignmentFixture.REQUIRED_ASSIGNMENT_ID;
    private static final String PRACTICE_ID = AssignmentFixture.PRACTICE_ASSIGNMENT_ID;

    @Mock
    private LinearSolvePartnerService linearSolvePartnerService;

    @Mock
    private StudyAssignmentService studyAssignmentService;

    @InjectMocks
    private StudyAsyncService studyAsyncService;

    private static Assignment assignment() {
        return AssignmentFixture.create(2);
    }

    private static ScoreboardResponse scoreboard(String assignmentId) {
        return new ScoreboardResponse(assignmentId, 0, List.of(), Map.of(), OffsetDateTime.now());
    }

    /** 두 조회를 모두 성공으로 스텁한다. 반환값은 어느 쪽인지 구분 가능하도록 과제 ID 를 심어 둔다. */
    private void givenBothScoreboards() {
        when(linearSolvePartnerService.fetchScoreboard(REQUIRED_ID)).thenReturn(scoreboard(REQUIRED_ID));
        when(linearSolvePartnerService.fetchScoreboard(PRACTICE_ID)).thenReturn(scoreboard(PRACTICE_ID));
    }

    @Test
    @DisplayName("두 과제 ID 로 스코어보드를 각각 조회한다 — 필수·선택은 LinearSolve 에서 과제 2건이다")
    void fetchesBothScoreboards() {
        Study study = StudyFixture.withId(1L);
        givenBothScoreboards();

        studyAsyncService.fetchAndProcessAssignments(ROUND, assignment(), study);

        verify(linearSolvePartnerService).fetchScoreboard(REQUIRED_ID);
        verify(linearSolvePartnerService).fetchScoreboard(PRACTICE_ID);
    }

    @Test
    @DisplayName("조회 결과를 그대로 채점에 넘긴다 — required 가 넷째 인자, practice 가 다섯째")
    void forwardsScoreboardsInOrder() {
        Study study = StudyFixture.withId(1L);
        Assignment assignment = assignment();
        ScoreboardResponse required = scoreboard(REQUIRED_ID);
        ScoreboardResponse practice = scoreboard(PRACTICE_ID);
        when(linearSolvePartnerService.fetchScoreboard(REQUIRED_ID)).thenReturn(required);
        when(linearSolvePartnerService.fetchScoreboard(PRACTICE_ID)).thenReturn(practice);

        studyAsyncService.fetchAndProcessAssignments(ROUND, assignment, study);

        // 가공 없이 그대로 넘어가야 한다 — 동일 인스턴스인지까지 확인한다.
        // 순서가 뒤바뀌면 필수/선택 채점이 통째로 뒤집힌다(타입이 같아 컴파일러는 잡지 못한다).
        verify(studyAssignmentService).updateAssignmentStatus(ROUND, assignment, study, required, practice);
    }

    @Test
    @DisplayName("조회가 먼저, 채점이 나중이다")
    void fetchesBeforeGrading() {
        Study study = StudyFixture.withId(1L);
        givenBothScoreboards();

        studyAsyncService.fetchAndProcessAssignments(ROUND, assignment(), study);

        InOrder inOrder = inOrder(linearSolvePartnerService, studyAssignmentService);
        inOrder.verify(linearSolvePartnerService).fetchScoreboard(REQUIRED_ID);
        inOrder.verify(linearSolvePartnerService).fetchScoreboard(PRACTICE_ID);
        inOrder.verify(studyAssignmentService).updateAssignmentStatus(any(), any(), any(), any(), any());
    }

    // 여기 있던 passesNullUrlsThrough("URL 이 null 이어도 그대로 넘긴다 — 검증 없음")는 삭제됐다.
    // 그 테스트가 고정하던 "검증이 전혀 없다"는 현 동작을 M0-3 이 의도적으로 바꿨다 — Assignment.create 가
    // 등록 시점에 URL 을 파싱하므로 URL 없는 과제는 애초에 만들어지지 않는다.
    // 대체 검증은 AssignmentTest 로 옮겼다(등록 시점 거부).

    /**
     * <b>실패는 호출자에게 전파되지 않는다.</b>
     *
     * <p>{@code @Async} + {@code void} 라 던져 봐야 아무도 받지 못한다. 그래서 이 클래스가 직접 삼키고 로그로 남긴다 — 던지는 것과의 차이는
     * "어느 스터디의 몇 회차가 왜 실패했는지"가 남느냐다.
     */
    @Nested
    @DisplayName("실패 처리")
    class Failure {

        @Test
        @DisplayName("첫 조회가 실패하면 채점을 호출하지 않고 예외도 던지지 않는다")
        void swallowsAndSkipsGrading_whenFirstFetchFails() {
            Study study = StudyFixture.withId(1L);
            when(linearSolvePartnerService.fetchScoreboard(REQUIRED_ID))
                    .thenThrow(new GeneralException(ErrorStatus.LINEARSOLVE_NOT_FOUND));

            assertThatCode(() -> studyAsyncService.fetchAndProcessAssignments(ROUND, assignment(), study))
                    .doesNotThrowAnyException();

            verify(studyAssignmentService, never()).updateAssignmentStatus(any(), any(), any(), any(), any());
        }

        /**
         * <b>부분 실패에서도 아무것도 반영되지 않는다.</b>
         *
         * <p>필수 스코어보드는 받았지만 선택 조회가 실패한 경우다. 두 응답을 <b>모두 받은 뒤에</b> 채점을 호출하므로 절반만 반영되는 일도, 과제가
         * 잠기는 일도 없다 — 강사가 같은 버튼을 다시 눌러 재시도할 수 있어야 한다.
         */
        @Test
        @DisplayName("두 번째 조회가 실패하면 아무것도 반영하지 않는다 — 과제도 잠기지 않는다")
        void reflectsNothing_whenSecondFetchFails() {
            Study study = StudyFixture.withId(1L);
            when(linearSolvePartnerService.fetchScoreboard(REQUIRED_ID)).thenReturn(scoreboard(REQUIRED_ID));
            when(linearSolvePartnerService.fetchScoreboard(PRACTICE_ID))
                    .thenThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH));

            assertThatCode(() -> studyAsyncService.fetchAndProcessAssignments(ROUND, assignment(), study))
                    .doesNotThrowAnyException();

            verify(studyAssignmentService, never()).updateAssignmentStatus(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("레이트리밋(429)도 삼키고 반영하지 않는다")
        void swallowsRateLimit() {
            Study study = StudyFixture.withId(1L);
            when(linearSolvePartnerService.fetchScoreboard(REQUIRED_ID))
                    .thenThrow(new GeneralException(ErrorStatus.LINEARSOLVE_RATE_LIMITED));

            assertThatCode(() -> studyAsyncService.fetchAndProcessAssignments(ROUND, assignment(), study))
                    .doesNotThrowAnyException();

            verify(studyAssignmentService, never()).updateAssignmentStatus(any(), any(), any(), any(), any());
        }

        /** {@link GeneralException} 이 아닌 실패도 밖으로 새지 않는다 — 여기서 새면 결국 아무 맥락 없이 사라진다. */
        @Test
        @DisplayName("분류되지 않은 RuntimeException 도 삼킨다")
        void swallowsUnclassifiedRuntimeException() {
            Study study = StudyFixture.withId(1L);
            when(linearSolvePartnerService.fetchScoreboard(REQUIRED_ID))
                    .thenThrow(new IllegalStateException("예상하지 못한 실패"));

            assertThatCode(() -> studyAsyncService.fetchAndProcessAssignments(ROUND, assignment(), study))
                    .doesNotThrowAnyException();

            verify(studyAssignmentService, never()).updateAssignmentStatus(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("채점 자체가 실패해도 예외가 밖으로 나가지 않는다")
        void swallowsGradingFailure() {
            Study study = StudyFixture.withId(1L);
            givenBothScoreboards();
            doThrow(new GeneralException(ErrorStatus.STUDY_NOT_FOUND))
                    .when(studyAssignmentService)
                    .updateAssignmentStatus(any(), any(), any(), any(), any());

            assertThatCode(() -> studyAsyncService.fetchAndProcessAssignments(ROUND, assignment(), study))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("@Async 계약")
    class AsyncContract {

        /**
         * {@code @Async} 가 붙어 있다는 사실 자체를 고정한다.
         *
         * <p>사소해 보이지만 이 애너테이션이 <b>채점 경로의 예외가 조용히 사라지는 이유</b>다. 반환형이 {@code void} 라 예외를 받아 볼
         * {@code Future} 조차 없고, 호출부는 실패를 알 방법이 없다. 그래서 이 클래스가 직접 예외를 잡아 로그를 남긴다({@link Failure}).
         *
         * <p>떼어 내면 요청 스레드가 스코어보드 조회 2회 동안 묶이므로, 제거는 의도적 결정이어야 한다.
         */
        @Test
        @DisplayName("fetchAndProcessAssignments 는 @Async 이고 반환형이 void 다 — 실패가 호출부에 도달하지 않는다")
        void methodIsAsyncAndFireAndForget() throws NoSuchMethodException {
            Method method = StudyAsyncService.class.getMethod(
                    "fetchAndProcessAssignments", Integer.class, Assignment.class, Study.class);

            assertThat(method.isAnnotationPresent(Async.class))
                    .as("@Async 가 사라지면 요청 스레드가 스코어보드 조회 동안 블로킹된다")
                    .isTrue();
            assertThat(method.getReturnType())
                    .as("void 라 Future 로 예외를 회수할 수단이 없다 — 실패가 조용히 사라지는 근본 원인")
                    .isEqualTo(void.class);
        }

        @Test
        @DisplayName("아무것도 호출하지 않으면 두 협력자 모두 건드리지 않는다")
        void noInteractionsWithoutInvocation() {
            verifyNoInteractions(linearSolvePartnerService, studyAssignmentService);
        }
    }
}
