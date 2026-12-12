package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV3Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV3Repository;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Season;
import com.hiarc.hiarc.domain.rating.domain.SeasonScoreV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.dto.response.MemberRatingInfoResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** {@link AdminRatingService} 회원 레이팅 조회 단위 테스트. */
@ExtendWith(MockitoExtension.class)
class AdminRatingServiceTest {

    @Mock
    private MemberV3Repository memberV3Repository;

    @Mock
    private RatingQueryService ratingQueryService;

    @Mock
    private RatingV3Repository ratingV3Repository;

    @Mock
    private SeasonScoreV3Repository seasonScoreV3Repository;

    @Mock
    private EventScoreV3Repository eventScoreV3Repository;

    @InjectMocks
    private AdminRatingService adminRatingService;

    private static void assertCode(Runnable call, ErrorStatus expected) {
        assertThatThrownBy(call::run)
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(expected);
    }

    @Nested
    @DisplayName("getMemberRating() 가드")
    class Guards {

        @Test
        @DisplayName("memberId로 조회 시 회원이 없으면 MEMBER_NOT_FOUND")
        void byMemberId_notFound() {
            when(memberV3Repository.findById(1L)).thenReturn(Optional.empty());

            assertCode(() -> adminRatingService.getMemberRating(1L, null), ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("handle로 조회 시 회원이 없으면 MEMBER_NOT_FOUND")
        void byHandle_notFound() {
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertCode(() -> adminRatingService.getMemberRating(null, "handle"), ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("memberId와 handle이 모두 없으면 BAD_REQUEST")
        void neitherProvided_badRequest() {
            assertCode(() -> adminRatingService.getMemberRating(null, null), ErrorStatus.BAD_REQUEST);
        }
    }

    @Nested
    @DisplayName("getMemberRating() 새 회원")
    class NewMember {

        /** 핸들이 같은 구 회원의 레이팅({@code rating_v2})을 끌어오지 않는다. */
        @Test
        @DisplayName("갱신 큐가 아직 처리하지 않은 회원이면 RATING_NOT_FOUND")
        void ratingNotYetAvailable() {
            MemberV3 member = MemberFixture.regular(1_000_000L, "hiarc");
            when(memberV3Repository.findByHandleIgnoreCase("hiarc")).thenReturn(Optional.of(member));
            when(ratingV3Repository.findByMember(member)).thenReturn(Optional.empty());

            assertCode(() -> adminRatingService.getMemberRating(null, "hiarc"), ErrorStatus.RATING_NOT_FOUND);
        }

        @Test
        @DisplayName("레이팅과 진행 중인 시즌 점수를 함께 내려준다")
        void returnsRatingWithSeasonScore() {
            MemberV3 member = MemberFixture.regular(1_000_000L, "hiarc");
            RatingV3 rating = RatingV3.createFor(member);
            rating.updateTier(Tier.MASTER, null);
            rating.increaseScore(30);
            Season season = Season.createSeason(
                    "시즌", LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1), null);
            SeasonScoreV3 seasonScore = SeasonScoreV3.createFor(season, null);
            seasonScore.increaseScore(12);
            when(memberV3Repository.findById(1_000_000L)).thenReturn(Optional.of(member));
            when(ratingV3Repository.findByMember(member)).thenReturn(Optional.of(rating));
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.of(season));
            when(seasonScoreV3Repository.findBySeasonAndMember(season, member)).thenReturn(Optional.of(seasonScore));
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());

            MemberRatingInfoResponse response = adminRatingService.getMemberRating(1_000_000L, null);

            assertThat(response.tier()).as("Master 는 31 로 내려간다").isEqualTo(31);
            assertThat(response.totalScore()).isEqualTo(30);
            assertThat(response.dailyScore()).isEqualTo(30);
            assertThat(response.currentSeasonScore()).isEqualTo(12);
            assertThat(response.currentEventScore()).isNull();
            assertThat(response.solvedCounts()).isEmpty();
        }
    }
}
