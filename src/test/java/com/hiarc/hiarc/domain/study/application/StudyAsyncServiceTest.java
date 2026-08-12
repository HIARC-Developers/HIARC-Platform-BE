package com.hiarc.hiarc.domain.study.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.study.domain.Assignment;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.boj.BojService;
import com.hiarc.hiarc.global.boj.dto.BojAssignmentScoreboardDto;
import com.hiarc.hiarc.global.boj.dto.BojScoreboardResponseDto;
import com.hiarc.hiarc.support.fixture.StudyFixture;
import java.lang.reflect.Method;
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
 * {@link StudyAsyncService} <b>특성화 테스트</b>.
 *
 * <p>이 클래스가 하는 일은 위임 하나뿐이다 — 과제의 두 URL 을 스크래핑에 넘기고, 받은 스코어보드를 채점에 넘긴다.
 * <b>그 연결 자체가 스코어보드 교체 이슈의 교체 지점</b>이므로, 지금의 연결 방식을 정확히 못박는다.
 *
 * <p>특히 <b>인자 순서</b>를 고정한다. {@code scrapeBojAssignmentScoreboards(requiredUrl, practiceUrl)} 의 두 인자는
 * 타입이 같은 {@code String} 이라, 뒤바뀌어도 컴파일은 되고 예외도 나지 않는다. 대신 필수/연습 채점이 통째로 뒤집힌다 —
 * 컴파일러가 잡아 주지 못하는 종류의 사고라 테스트로 막는다.
 *
 * <p><b>동기 실행 방식에 대하여.</b> {@code @Async} 는 Spring 프록시가 가로챌 때만 동작한다. 이 테스트는 프록시 없이 대상 객체의
 * 메서드를 <b>직접 호출</b>하므로 자연히 동기 실행되고, 별도 executor 설정이 필요 없다. 통합 테스트 쪽에서는
 * {@code app.async.enabled=false} + {@link com.hiarc.hiarc.support.TestSyncExecutorConfig}(SyncTaskExecutor) 조합이
 * 같은 결정성을 만들어 준다 — 두 경로 모두 비동기 타이밍에 의존하지 않는다.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StudyAsyncService — 스크래핑→채점 위임 계약")
class StudyAsyncServiceTest {

    private static final Integer ROUND = 3;
    private static final String REQUIRED_URL = "https://boj.example/group/required";
    private static final String PRACTICE_URL = "https://boj.example/group/practice";

    @Mock
    private BojService bojService;

    @Mock
    private StudyAssignmentService studyAssignmentService;

    @InjectMocks
    private StudyAsyncService studyAsyncService;

    private static Assignment assignment() {
        return Assignment.create(REQUIRED_URL, PRACTICE_URL, 2);
    }

    private static BojAssignmentScoreboardDto scoreboards() {
        BojScoreboardResponseDto empty = new BojScoreboardResponseDto(0, List.of(), Map.of());
        return new BojAssignmentScoreboardDto(empty, empty);
    }

    @Test
    @DisplayName("과제의 두 URL 을 그대로 스크래핑에 넘긴다 — required 가 첫 인자, practice 가 두 번째")
    void passesBothUrlsInOrder() {
        Study study = StudyFixture.withId(1L);
        Assignment assignment = assignment();
        when(bojService.scrapeBojAssignmentScoreboards(REQUIRED_URL, PRACTICE_URL))
                .thenReturn(scoreboards());

        studyAsyncService.scrapeAndProcessAssignments(ROUND, assignment, study);

        // 인자 순서가 뒤바뀌면 이 검증이 실패한다 (타입이 같아 컴파일러는 잡지 못한다)
        verify(bojService).scrapeBojAssignmentScoreboards(REQUIRED_URL, PRACTICE_URL);
    }

    @Test
    @DisplayName("스크래핑 결과를 그대로 채점에 넘긴다 — round·assignment·study 도 동일 객체로 전달")
    void forwardsScoreboardsToAssignmentService() {
        Study study = StudyFixture.withId(1L);
        Assignment assignment = assignment();
        BojAssignmentScoreboardDto scoreboards = scoreboards();
        when(bojService.scrapeBojAssignmentScoreboards(REQUIRED_URL, PRACTICE_URL))
                .thenReturn(scoreboards);

        studyAsyncService.scrapeAndProcessAssignments(ROUND, assignment, study);

        // 가공 없이 그대로 넘어가야 한다 — 동일 인스턴스인지까지 확인한다
        verify(studyAssignmentService).updateAssignmentStatus(ROUND, assignment, study, scoreboards);
    }

    @Test
    @DisplayName("스크래핑이 먼저, 채점이 나중이다")
    void scrapesBeforeGrading() {
        Study study = StudyFixture.withId(1L);
        Assignment assignment = assignment();
        when(bojService.scrapeBojAssignmentScoreboards(REQUIRED_URL, PRACTICE_URL))
                .thenReturn(scoreboards());

        studyAsyncService.scrapeAndProcessAssignments(ROUND, assignment, study);

        InOrder inOrder = inOrder(bojService, studyAssignmentService);
        inOrder.verify(bojService).scrapeBojAssignmentScoreboards(REQUIRED_URL, PRACTICE_URL);
        inOrder.verify(studyAssignmentService).updateAssignmentStatus(any(), any(), any(), any());
    }

    /**
     * 현 동작: URL 검증이 전혀 없다.
     *
     * <p>과제가 URL 없이 만들어졌으면 {@code null} 이 그대로 스크래핑으로 넘어간다. 여기서 막지 않는다는 사실 자체를 고정한다 —
     * 교체 이슈가 검증을 넣기로 하면 이 테스트가 깨져 <b>의도된 변경</b>임을 드러낸다.
     */
    @Test
    @DisplayName("URL 이 null 이어도 그대로 넘긴다 (검증 없음)")
    void passesNullUrlsThrough() {
        Study study = StudyFixture.withId(1L);
        Assignment assignment = Assignment.create(null, null, 0);
        when(bojService.scrapeBojAssignmentScoreboards(null, null)).thenReturn(scoreboards());

        studyAsyncService.scrapeAndProcessAssignments(ROUND, assignment, study);

        verify(bojService).scrapeBojAssignmentScoreboards(null, null);
    }

    /**
     * 현 동작: 스크래핑이 실패하면 채점은 아예 일어나지 않는다.
     *
     * <p>예외를 잡지 않으므로 그대로 전파된다 — 다만 호출부가 {@code @Async} 라 <b>호출자에게는 도달하지 않는다</b>({@link
     * AsyncContract}). 즉 스크래핑 실패 시 과제 상태도, 과제 잠금도 바뀌지 않는다.
     */
    @Test
    @DisplayName("스크래핑이 실패하면 채점을 호출하지 않는다")
    void skipsGrading_whenScrapingThrows() {
        Study study = StudyFixture.withId(1L);
        Assignment assignment = assignment();
        when(bojService.scrapeBojAssignmentScoreboards(REQUIRED_URL, PRACTICE_URL))
                .thenThrow(new IllegalStateException("스크래핑 실패"));

        try {
            studyAsyncService.scrapeAndProcessAssignments(ROUND, assignment, study);
        } catch (IllegalStateException expected) {
            // 이 클래스는 예외를 잡지 않는다 — 현 동작 그대로
        }

        verify(studyAssignmentService, never()).updateAssignmentStatus(any(), any(), any(), any());
    }

    @Nested
    @DisplayName("@Async 계약")
    class AsyncContract {

        /**
         * {@code @Async} 가 붙어 있다는 사실 자체를 고정한다.
         *
         * <p>사소해 보이지만 이 애너테이션이 <b>채점 경로의 예외가 조용히 사라지는 이유</b>다. 반환형이 {@code void} 라 예외를 받아 볼
         * {@code Future} 조차 없고, 호출부는 실패를 알 방법이 없다 — {@code StudyAssignmentService} 의 NPE 가 아무 로그 없이
         * 삼켜지는 것도 이 때문이다.
         *
         * <p>떼어 내면 요청 스레드가 스크래핑(최대 5회 재시도 + Lambda 호출) 동안 묶이므로, 제거는 의도적 결정이어야 한다.
         */
        @Test
        @DisplayName("scrapeAndProcessAssignments 는 @Async 이고 반환형이 void 다 — 실패가 호출부에 도달하지 않는다")
        void methodIsAsyncAndFireAndForget() throws NoSuchMethodException {
            Method method = StudyAsyncService.class.getMethod(
                    "scrapeAndProcessAssignments", Integer.class, Assignment.class, Study.class);

            assertThat(method.isAnnotationPresent(Async.class))
                    .as("@Async 가 사라지면 요청 스레드가 스크래핑 동안 블로킹된다")
                    .isTrue();
            assertThat(method.getReturnType())
                    .as("void 라 Future 로 예외를 회수할 수단이 없다 — 실패가 조용히 사라지는 근본 원인")
                    .isEqualTo(void.class);
        }

        @Test
        @DisplayName("아무것도 호출하지 않으면 두 협력자 모두 건드리지 않는다")
        void noInteractionsWithoutInvocation() {
            verifyNoInteractions(bojService, studyAssignmentService);
        }
    }
}
