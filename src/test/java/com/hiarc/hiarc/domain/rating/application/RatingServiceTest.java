package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.rating.dao.EventScoreRepository;
import com.hiarc.hiarc.domain.rating.dao.RatingRepository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreRepository;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.dto.response.RatingDivisionRankingResponse;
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
import org.springframework.data.domain.Pageable;

/**
 * {@link RatingService} 조회 가드·위임 단위 테스트.
 *
 * <p>현재 학기 부재 시 SEMESTER_NOT_FOUND 가드, 이벤트/시즌 유무에 따른 랭킹 조회 위임 경로를 검증한다.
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
    private RatingRepository ratingRepository;

    @Mock
    private EventScoreRepository eventScoreRepository;

    @Mock
    private SeasonScoreRepository seasonScoreRepository;

    @InjectMocks
    private RatingService ratingService;

    private final Semester semester = Semester.createSemester(2026, SemesterType.FIRST);

    private Season season() {
        return Season.createSeason(
                "시즌", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), semester);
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
        @DisplayName("진행중 이벤트가 있으면 이벤트 정보를 반환한다")
        void eventPresent() {
            Event event = Event.createEvent(
                    "이벤트",
                    2,
                    LocalDateTime.now().minusDays(1),
                    LocalDateTime.now().plusDays(1),
                    season());
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event));

            assertThat(ratingService.getCurrentRatingInfo().currentEvent()).isNotNull();
        }
    }

    @Nested
    @DisplayName("getDivisionRanking() 위임")
    class DivisionRankingDelegation {

        @Test
        @DisplayName("이벤트·시즌이 없으면 학기 기준 랭킹 조회로 위임한다")
        void delegatesToSemesterRanking() {
            when(semesterQueryService.getCurrentSemester()).thenReturn(Optional.of(semester));
            when(semesterMemberRepository.findRatingsBySemesterAndDivision(any(), any(), any()))
                    .thenReturn(List.of());
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());
            when(ratingRepository.findDivisionRankingBySemester(any(), any())).thenReturn(List.of());

            RatingDivisionRankingResponse response = ratingService.getDivisionRanking(1);

            assertThat(response.streakRatio()).isZero();
            verify(ratingRepository).findDivisionRankingBySemester(any(), any());
        }
    }
}
