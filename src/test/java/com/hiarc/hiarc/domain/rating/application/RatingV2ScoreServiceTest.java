package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Event;
import com.hiarc.hiarc.domain.rating.domain.EventScoreV2;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterType;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerTierDto;
import com.hiarc.hiarc.global.linearsolve.dto.ProblemTierStat;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import com.hiarc.hiarc.support.fixture.LegacyFixture;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link RatingV2ScoreService} 단위 테스트.
 *
 * <p>고정하려는 것은 네 가지다 — <b>이벤트 배율이 시즌·총점에도 전파되는지</b>, <b>점수가 0 이어도 커서가 전진하는지</b>, <b>시즌 디비전
 * 스냅샷이 언제 확정되는지</b>(구 초기화 래치의 유일한 잔여 용도 — 티어 갱신 경로만 확정한다), 그리고 <b>시즌 중에는 라이브 디비전이
 * 스냅샷에 동결되는지</b>.
 */
@ExtendWith(MockitoExtension.class)
class RatingV2ScoreServiceTest {

    private static final OffsetDateTime WINDOW_END =
            OffsetDateTime.of(2026, 5, 20, 14, 30, 0, 0, ZoneOffset.ofHours(9));

    /** GOLD_5 = level 11, tierRating 12. 2문제 → 24점. */
    private static final UserSolvedStats TWO_GOLD5 =
            new UserSolvedStats(2, List.of(new ProblemTierStat(new PartnerTierDto(11, "Gold V", null), 2)));

    private static final int EXPECTED_SCORE = Tier.GOLD_5.getTierRating() * 2;

    @Mock
    private RatingV2Repository ratingV2Repository;

    @Mock
    private SeasonScoreV2Repository seasonScoreV2Repository;

    @Mock
    private EventScoreV2Repository eventScoreV2Repository;

    @Mock
    private RatingQueryService ratingQueryService;

    @InjectMocks
    private RatingV2ScoreService service;

    private LegacyMember member;
    private LegacySemesterMember semesterMember;
    private RatingV2 rating;

    @BeforeEach
    void setUp() {
        member = LegacyFixture.member("회원");
        Semester semester = Semester.createSemester(2026, SemesterType.FIRST);
        semesterMember = LegacyFixture.approvedSemesterMember(semester, member);
        rating = RatingV2.createFor(member);
        lenient().when(ratingV2Repository.findByMember(member)).thenReturn(Optional.of(rating));
    }

    private Season inProgressSeason() {
        return Season.createSeason(
                "시즌",
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now().plusDays(30),
                Semester.createSemester(2026, SemesterType.FIRST));
    }

    private Event inProgressEvent(int multiplier) {
        return Event.createEvent(
                "이벤트",
                multiplier,
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now().plusDays(1),
                inProgressSeason());
    }

    /** {@code save} 가 인자를 그대로 돌려주게 한다 — {@code orElseGet(...save(...))} 경로용. */
    private void seasonSaveEchoes() {
        lenient()
                .when(seasonScoreV2Repository.save(any(SeasonScoreV2.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void eventSaveEchoes() {
        lenient()
                .when(eventScoreV2Repository.save(any(EventScoreV2.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Nested
    @DisplayName("applySolvedStats — 점수 반영")
    class ApplySolvedStats {

        @Test
        @DisplayName("시즌·이벤트가 없으면 총점만 오른다")
        void updatesOnlyTotalScoreOutsideSeason() {
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());

            service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END);

            assertThat(rating.getTotalScore()).isEqualTo(EXPECTED_SCORE);
            assertThat(rating.getDailyScore()).isEqualTo(EXPECTED_SCORE);
            verify(seasonScoreV2Repository, never()).save(any());
            verify(eventScoreV2Repository, never()).save(any());
        }

        @Test
        @DisplayName("시즌 중이면 시즌 점수 행을 만들어 반영한다 — 디비전은 확정하지 않는다")
        void createsSeasonScoreWhenAbsent() {
            Season season = inProgressSeason();
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .thenReturn(Optional.empty());
            seasonSaveEchoes();

            service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END);

            ArgumentCaptor<SeasonScoreV2> saved = ArgumentCaptor.forClass(SeasonScoreV2.class);
            verify(seasonScoreV2Repository).save(saved.capture());
            assertThat(saved.getValue().getDivision())
                    .as("점수 경로의 rating.getTier() 는 티어 갱신이 실패한 틱에 낡은 값일 수 있어 확정에 쓰지 않는다")
                    .isNull();
            assertThat(rating.getTotalScore()).isEqualTo(EXPECTED_SCORE);
        }

        @Test
        @DisplayName("점수 반영은 미리 만들어진 행의 빈 디비전도 확정하지 않는다 — 확정은 티어 갱신 경로만 한다")
        void scorePathLeavesDivisionUnconfirmed() {
            Season season = inProgressSeason();
            SeasonScoreV2 preCreated = SeasonScoreV2.createFor(season, semesterMember);
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .thenReturn(Optional.of(preCreated));

            service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END);

            assertThat(preCreated.getScore()).isEqualTo(EXPECTED_SCORE);
            assertThat(preCreated.getDivision())
                    .as("낡은 티어로 확정되면 null 가드 때문에 영구히 교정되지 않는다 — 다음 성공 티어 틱이 확정한다")
                    .isNull();
        }

        @Test
        @DisplayName("기존 시즌 점수가 있으면 거기에 누적한다")
        void increasesExistingSeasonScore() {
            Season season = inProgressSeason();
            SeasonScoreV2 existing = SeasonScoreV2.createFor(season, semesterMember);
            existing.updateDivision(Tier.GOLD_5);
            existing.increaseScore(100);
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .thenReturn(Optional.of(existing));

            service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END);

            assertThat(existing.getScore()).isEqualTo(100 + EXPECTED_SCORE);
            verify(seasonScoreV2Repository, never()).save(any());
        }

        @Test
        @DisplayName("이벤트 배율은 이벤트·시즌·총점 모두에 적용된다")
        void eventMultiplierPropagates() {
            Season season = inProgressSeason();
            Event event = inProgressEvent(2);
            SeasonScoreV2 seasonScore = SeasonScoreV2.createFor(season, semesterMember);
            seasonScore.updateDivision(Tier.GOLD_5);
            EventScoreV2 eventScore = EventScoreV2.createFor(event, semesterMember);
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event));
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(eventScoreV2Repository.findByEventAndSemesterMember(event, semesterMember))
                    .thenReturn(Optional.of(eventScore));
            when(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .thenReturn(Optional.of(seasonScore));

            service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END);

            assertThat(eventScore.getScore()).isEqualTo(EXPECTED_SCORE * 2);
            assertThat(seasonScore.getScore())
                    .as("구 RatingScoreService 는 배율을 곱한 값을 시즌 점수에도 그대로 썼다")
                    .isEqualTo(EXPECTED_SCORE * 2);
            assertThat(rating.getTotalScore()).isEqualTo(EXPECTED_SCORE * 2);
        }

        @Test
        @DisplayName("이벤트 점수 행이 없으면 만든다")
        void createsEventScoreWhenAbsent() {
            Event event = inProgressEvent(3);
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.of(event));
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());
            when(eventScoreV2Repository.findByEventAndSemesterMember(event, semesterMember))
                    .thenReturn(Optional.empty());
            eventSaveEchoes();

            service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END);

            verify(eventScoreV2Repository).save(any(EventScoreV2.class));
            assertThat(rating.getTotalScore()).isEqualTo(EXPECTED_SCORE * 3);
        }

        @Test
        @DisplayName("RatingV2 가 없으면 RATING_NOT_FOUND")
        void throwsWhenRatingMissing() {
            when(ratingV2Repository.findByMember(member)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("applySolvedStats — 커서 전진")
    class CursorAdvance {

        @Test
        @DisplayName("점수를 반영하면 커서가 구간 끝으로 전진한다")
        void advancesAfterScoring() {
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());

            service.applySolvedStats(semesterMember, TWO_GOLD5, WINDOW_END);

            assertThat(rating.getStatsCursorAt()).isEqualTo(WINDOW_END);
        }

        @Test
        @DisplayName("점수가 0 이어도 커서는 전진한다 — 전진하지 않으면 같은 구간을 영원히 다시 조회한다")
        void advancesEvenWithZeroScore() {
            service.applySolvedStats(semesterMember, new UserSolvedStats(0, List.of()), WINDOW_END);

            assertThat(rating.getStatsCursorAt()).isEqualTo(WINDOW_END);
            assertThat(rating.getTotalScore()).isZero();
        }

        @Test
        @DisplayName("stats 가 null 이어도 커서는 전진한다 — 응답 users 맵에 없던 회원이다")
        void advancesWithNullStats() {
            service.applySolvedStats(semesterMember, null, WINDOW_END);

            assertThat(rating.getStatsCursorAt()).isEqualTo(WINDOW_END);
        }

        @Test
        @DisplayName("점수가 0 이면 시즌·이벤트 점수 행을 만들지 않는다")
        void doesNotCreateScoreRowsForZero() {
            service.applySolvedStats(semesterMember, new UserSolvedStats(0, List.of()), WINDOW_END);

            verify(seasonScoreV2Repository, never()).save(any());
            verify(eventScoreV2Repository, never()).save(any());
            verify(ratingQueryService, never()).getCurrentSeason();
            verify(ratingQueryService, never()).getCurrentEvent();
        }
    }

    @Nested
    @DisplayName("updateTier — 티어 갱신·시즌 디비전 스냅샷·디비전 동결")
    class UpdateTier {

        @Test
        @DisplayName("시즌이 없으면 티어와 디비전을 함께 갱신한다")
        void updatesTierAndDivision() {
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());

            service.updateTier(semesterMember, Tier.PLATINUM_5);

            assertThat(rating.getTier()).isEqualTo(Tier.PLATINUM_5);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_1);
        }

        @Test
        @DisplayName("시즌 중이고 점수 행이 없으면 만들면서 디비전을 확정하고, 라이브 디비전도 그 값으로 동기화한다")
        void snapshotsDivisionOnFirstObservation() {
            Season season = inProgressSeason();
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .thenReturn(Optional.empty());
            seasonSaveEchoes();

            service.updateTier(semesterMember, Tier.GOLD_5);

            verify(seasonScoreV2Repository).save(any(SeasonScoreV2.class));
            assertThat(rating.getTier()).isEqualTo(Tier.GOLD_5);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_2);
        }

        @Test
        @DisplayName("행이 이미 있고 디비전이 비어 있으면 채운다 — 관리자 일괄 생성이 티어 관측보다 먼저인 경우")
        void fillsDivisionOnPreCreatedRow() {
            Season season = inProgressSeason();
            SeasonScoreV2 preCreated = SeasonScoreV2.createFor(season, semesterMember);
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .thenReturn(Optional.of(preCreated));

            service.updateTier(semesterMember, Tier.PLATINUM_5);

            assertThat(preCreated.getDivision())
                    .as("행 존재로 '첫 관측' 을 판정하면 미리 만들어진 행은 디비전이 영원히 null 이라 디비전 랭킹에서 통째로 빠진다")
                    .isEqualTo(Division.DIV_1);
            assertThat(rating.getDivision()).isEqualTo(Division.DIV_1);
        }

        @Test
        @DisplayName("이미 확정된 디비전은 덮어쓰지 않고, 라이브 디비전도 시즌 중에는 스냅샷에 동결된다")
        void freezesDivisionDuringSeason() {
            Season season = inProgressSeason();
            SeasonScoreV2 existing = SeasonScoreV2.createFor(season, semesterMember);
            existing.updateDivision(Tier.SILVER_5); // DIV_3 로 확정
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(seasonScoreV2Repository.findBySeasonAndSemesterMember(season, semesterMember))
                    .thenReturn(Optional.of(existing));

            service.updateTier(semesterMember, Tier.RUBY_1); // DIV_1 상당으로 승급

            assertThat(existing.getDivision()).isEqualTo(Division.DIV_3);
            assertThat(rating.getTier()).as("티어는 시즌 중에도 자유롭게 오른다").isEqualTo(Tier.RUBY_1);
            assertThat(rating.getDivision())
                    .as("디비전은 시즌 동안 바뀌면 안 된다 — 시즌 스냅샷 값에 동결된다")
                    .isEqualTo(Division.DIV_3);
        }

        @Test
        @DisplayName("시즌이 없으면 시즌 점수를 건드리지 않는다")
        void skipsSeasonScoreOutsideSeason() {
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());

            service.updateTier(semesterMember, Tier.GOLD_5);

            verify(seasonScoreV2Repository, never()).save(any());
        }

        @Test
        @DisplayName("RatingV2 가 없으면 RATING_NOT_FOUND")
        void throwsWhenRatingMissing() {
            when(ratingV2Repository.findByMember(member)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.updateTier(semesterMember, Tier.GOLD_5))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.RATING_NOT_FOUND);
        }
    }
}
