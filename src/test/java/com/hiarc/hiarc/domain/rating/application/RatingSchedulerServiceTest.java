package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.RatingUpdateWaitingQueue;
import com.hiarc.hiarc.domain.rating.dao.RatingRepository;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.solvedac.SolvedAcService;
import com.hiarc.hiarc.global.util.RatingUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link RatingSchedulerService} 레이팅 갱신 큐 단위 테스트.
 *
 * <p>{@code @Scheduled} 와 무관하게 public 메서드를 직접 호출한다. solved.ac 연동은 반드시 목킹한다.
 */
@ExtendWith(MockitoExtension.class)
class RatingSchedulerServiceTest {

    @Mock
    private RatingUpdateWaitingQueue queue;

    @Mock
    private SolvedAcService solvedAcService;

    @Mock
    private RatingUtil ratingUtil;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private RatingRepository ratingRepository;

    @InjectMocks
    private RatingSchedulerService scheduler;

    private final Semester semester = Semester.createSemester(2026, SemesterType.FIRST);

    private Member memberWithHandle(Long id, String handle) {
        return MemberFixture.regular(id, handle);
    }

    @Nested
    @DisplayName("fill*UpdateQueue()")
    class FillQueue {

        @Test
        @DisplayName("현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void noSemester() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> scheduler.fillProblemUpdateQueue())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("승인 회원들의 handle을 문제 수 업데이트 큐에 넣는다")
        void fillsProblemQueue() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(semesterMemberRepository.findAllMemberBySemesterOrderById(
                            eq(semester), eq(ApplicationStatus.APPROVED), any()))
                    .thenReturn(List.of(memberWithHandle(1L, "h1"), memberWithHandle(2L, "h2")));
            when(queue.offerToProblemQueue(any())).thenReturn(true);

            scheduler.fillProblemUpdateQueue();

            verify(queue).offerToProblemQueue("h1");
            verify(queue).offerToProblemQueue("h2");
        }

        @Test
        @DisplayName("승인 회원들의 handle을 티어 업데이트 큐에 넣는다")
        void fillsTierQueue() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(semesterMemberRepository.findAllMemberBySemesterOrderById(
                            eq(semester), eq(ApplicationStatus.APPROVED), any()))
                    .thenReturn(List.of(memberWithHandle(1L, "h1")));
            when(queue.offerToTierQueue(any())).thenReturn(true);

            scheduler.fillTierUpdateQueue();

            verify(queue).offerToTierQueue("h1");
        }
    }

    @Nested
    @DisplayName("process*UpdateQueue()")
    class ProcessQueue {

        @Test
        @DisplayName("문제 큐가 비어 있으면 solved.ac를 호출하지 않는다")
        void emptyProblemQueue() {
            when(queue.pollFromProblemQueue()).thenReturn(null);

            scheduler.processProblemUpdateQueue();

            verify(solvedAcService, never()).fetchProblemStats(any());
        }

        @Test
        @DisplayName("문제 큐에서 꺼낸 handle의 통계를 조회해 레이팅에 반영한다")
        void processesProblemQueue() {
            when(queue.pollFromProblemQueue()).thenReturn("h1");

            scheduler.processProblemUpdateQueue();

            verify(solvedAcService).fetchProblemStats("h1");
            verify(ratingUtil).updateRatingStats(eq("h1"), any());
        }

        @Test
        @DisplayName("티어 큐가 비어 있으면 solved.ac를 호출하지 않는다")
        void emptyTierQueue() {
            when(queue.pollFromTierQueue()).thenReturn(null);

            scheduler.processTierUpdateQueue();

            verify(solvedAcService, never()).fetchTier(any());
        }
    }

    @Test
    @DisplayName("resetDailyStatus는 벌크로 일일 점수·스트릭을 초기화한다")
    void resetDailyStatus() {
        scheduler.resetDailyStatus();

        verify(ratingRepository).resetAllDailyScoreAndStreak(any(LocalDate.class));
    }
}
