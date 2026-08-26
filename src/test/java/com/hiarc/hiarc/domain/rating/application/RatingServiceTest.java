package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingDivisionRankingResponse;
import com.hiarc.hiarc.domain.rating.dto.response.RatingInfoResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * {@link RatingService} 조회 가드·위임 단위 테스트.
 *
 * <p>현재 학기 부재 시 SEMESTER_NOT_FOUND 가드, 이벤트/시즌 유무에 따른 랭킹 조회 위임 경로를 검증한다. 세 조회가 공유하는 분기
 * 규칙 — <b>시즌 중일 때만 시즌·이벤트 점수, 아니면 학기 total</b>, 시즌 밖 이벤트는 무시 — 을 여기서 고정한다.
 */
@ExtendWith(MockitoExtension.class)
class RatingServiceTest {

    @Mock
    private RatingQueryService ratingQueryService;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private SemesterQueryService semesterQueryService;

    @Mock
    private RatingV2Repository ratingV2Repository;

    @Mock
    private EventScoreV2Repository eventScoreV2Repository;

    @Mock
    private SeasonScoreV2Repository seasonScoreV2Repository;

    @InjectMocks
    private RatingService ratingService;

    private final Semester semester = Semester.createSemester(2026, SemesterType.FIRST);

    private Season season() {
        return Season.createSeason(
                "시즌", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), semester);
    }

    private Event event(Season season) {
        return Event.createEvent(
                "이벤트", 2, LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), season);
    }

    @Nested
    @DisplayName("현재 학기 부재 가드")
    class NoSemesterGuards {

        @Test
        @DisplayName("getDivisionRanking - 현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void divisionRanking_noSemester() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> ratingService.getDivisionRanking(1))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("getStreakRanking - 현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void streakRanking_noSemester() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> ratingService.getStreakRanking(Pageable.unpaged()))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }

        @Test
        @DisplayName("getRatingOverview - 현재 학기가 없으면 SEMESTER_NOT_FOUND")
        void overview_noSemester() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.empty());

            assertThatThrownBy(() -> ratingService.getRatingOverview())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.SEMESTER_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("getCurrentRatingInfo()")
    class GetCurrentRatingInfo {

        @Test
        @DisplayName("진행중 이벤트·시즌이 없으면 빈 응답을 반환한다")
        void noEventNoSeason() {
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());

            assertThat(ratingService.getCurrentRatingInfo()).isNotNull();
        }

        @Test
        @DisplayName("진행중 시즌만 있으면 시즌 정보를 반환한다")
        void seasonOnly() {
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season()));

            assertThat(ratingService.getCurrentRatingInfo().currentSeason()).isNotNull();
        }

        @Test
        @DisplayName("시즌·이벤트가 모두 진행중이면 둘 다 반환한다")
        void seasonAndEvent() {
            Season season = season();
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event(season)));

            RatingInfoResponse response = ratingService.getCurrentRatingInfo();

            assertThat(response.currentSeason()).isNotNull();
            assertThat(response.currentEvent()).isNotNull();
        }

        @Test
        @DisplayName("이벤트가 진행중이어도 시즌이 아니면 빈 응답이다 — 시즌 밖에서는 total 이 기준이다")
        void ignoresEventOutsideSeason() {
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event(season())));

            RatingInfoResponse response = ratingService.getCurrentRatingInfo();

            assertThat(response.currentSeason()).isNull();
            assertThat(response.currentEvent()).isNull();
        }
    }

    @Nested
    @DisplayName("getDivisionRanking() 위임")
    class DivisionRankingDelegation {

        @Test
        @DisplayName("이벤트·시즌이 없으면 학기 기준 랭킹 조회로 위임한다")
        void delegatesToSemesterRanking() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(ratingV2Repository.findAllBySemesterAndDivision(any(), any())).thenReturn(List.of());
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());
            when(ratingV2Repository.findDivisionRankingBySemester(any(), any())).thenReturn(List.of());

            RatingDivisionRankingResponse response = ratingService.getDivisionRanking(1);

            assertThat(response.streakRatio()).isZero();
            verify(ratingV2Repository).findDivisionRankingBySemester(any(), any());
        }

        @Test
        @DisplayName("시즌 중이면 시즌 랭킹 조회로 위임한다")
        void delegatesToSeasonRanking() {
            Season season = season();
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(ratingV2Repository.findAllBySemesterAndDivision(any(), any())).thenReturn(List.of());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(seasonScoreV2Repository.findDivisionRankingBySeason(any(), any()))
                    .thenReturn(List.of());

            ratingService.getDivisionRanking(1);

            verify(seasonScoreV2Repository).findDivisionRankingBySeason(any(), eq(season));
        }

        @Test
        @DisplayName("시즌·이벤트가 모두 진행중이면 이벤트 랭킹으로 위임하되, 시즌 인자는 진행 중인 시즌이다")
        void delegatesToEventRankingWithCurrentSeason() {
            Season progressSeason = season();
            Event event = event(season()); // 이벤트에 걸린 시즌이 다른 인스턴스여도 진행 중인 시즌을 쓴다
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(ratingV2Repository.findAllBySemesterAndDivision(any(), any())).thenReturn(List.of());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(progressSeason));
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event));
            when(eventScoreV2Repository.findDivisionRankingBySeasonAndEvent(any(), any(), any()))
                    .thenReturn(List.of());

            ratingService.getDivisionRanking(1);

            verify(eventScoreV2Repository).findDivisionRankingBySeasonAndEvent(any(), eq(progressSeason), eq(event));
        }

        @Test
        @DisplayName("이벤트만 있고 시즌이 없으면 학기 랭킹으로 위임한다 — 시즌 밖 이벤트는 무시한다")
        void ignoresEventWithoutSeason() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(ratingV2Repository.findAllBySemesterAndDivision(any(), any())).thenReturn(List.of());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event(season())));
            when(ratingV2Repository.findDivisionRankingBySemester(any(), any())).thenReturn(List.of());

            ratingService.getDivisionRanking(1);

            verify(ratingV2Repository).findDivisionRankingBySemester(any(), any());
            verify(eventScoreV2Repository, never()).findDivisionRankingBySeasonAndEvent(any(), any(), any());
        }
    }

    @Nested
    @DisplayName("getRatingOverview() 위임 — 시즌 중이면 시즌 점수, 아니면 총점")
    class OverviewDelegation {

        @Test
        @DisplayName("시즌이 없으면 학기 총점 랭킹으로 위임한다")
        void delegatesToSemesterRankingOutsideSeason() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingV2Repository.findDivisionRankingBySemester(any(), any(), any()))
                    .thenReturn(Page.empty());
            when(ratingV2Repository.findStreakRankingBySemester(any(), any(), any()))
                    .thenReturn(Page.empty());

            ratingService.getRatingOverview();

            verify(ratingV2Repository, times(3)).findDivisionRankingBySemester(any(), eq(semester), any());
        }

        @Test
        @DisplayName("시즌 중이면 시즌 점수 랭킹으로 위임한다")
        void delegatesToSeasonRankingDuringSeason() {
            Season season = season();
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(seasonScoreV2Repository.findDivisionRankingBySeason(any(), any(), any()))
                    .thenReturn(Page.empty());
            when(ratingV2Repository.findStreakRankingBySemester(any(), any(), any()))
                    .thenReturn(Page.empty());

            ratingService.getRatingOverview();

            verify(seasonScoreV2Repository, times(3)).findDivisionRankingBySeason(any(), eq(season), any());
            verify(ratingV2Repository, never()).findDivisionRankingBySemester(any(), any(), any());
        }

        @Test
        @DisplayName("시즌·이벤트 중이면 이벤트 소스로 위임하되, 시즌 인자는 진행 중인 시즌이다")
        void delegatesToEventSourceWithCurrentSeason() {
            Season progressSeason = season();
            Event event = event(season());
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(progressSeason));
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event));
            when(eventScoreV2Repository.findDivisionRankingBySeasonAndEvent(any(), any(), any(), any()))
                    .thenReturn(Page.empty());
            when(eventScoreV2Repository.findRankingByEvent(any(), any(), any())).thenReturn(Page.empty());
            when(ratingV2Repository.findStreakRankingBySemester(any(), any(), any()))
                    .thenReturn(Page.empty());

            ratingService.getRatingOverview();

            verify(eventScoreV2Repository, times(3))
                    .findDivisionRankingBySeasonAndEvent(any(), eq(progressSeason), eq(event), any());
            verify(eventScoreV2Repository).findRankingByEvent(eq(progressSeason), eq(event), any());
        }
    }
}
