package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.dao.EventScoreV2Repository;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.dao.SeasonScoreV2Repository;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.dto.response.MemberRatingInfoResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link AdminRatingService} 회원 레이팅 조회 가드·점수 조회 위임 단위 테스트.
 */
@ExtendWith(MockitoExtension.class)
class AdminRatingServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private RatingQueryService ratingQueryService;

    @Mock
    private SeasonScoreV2Repository seasonScoreV2Repository;

    @Mock
    private EventScoreV2Repository eventScoreV2Repository;

    @Mock
    private RatingV2Repository ratingV2Repository;

    @InjectMocks
    private AdminRatingService adminRatingService;

    @Nested
    @DisplayName("getMemberRating() 가드")
    class Guards {

        @Test
        @DisplayName("memberId로 조회 시 회원이 없으면 MEMBER_NOT_FOUND")
        void byMemberId_notFound() {
            when(memberRepository.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminRatingService.getMemberRating(1L, null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("linearSolveHandle로 조회 시 회원이 없으면 MEMBER_NOT_FOUND")
        void byLinearSolveHandle_notFound() {
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> adminRatingService.getMemberRating(null, "handle"))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("memberId와 linearSolveHandle이 모두 없으면 BAD_REQUEST")
        void neitherProvided_badRequest() {
            assertThatThrownBy(() -> adminRatingService.getMemberRating(null, null))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.BAD_REQUEST);
        }
    }

    @Nested
    @DisplayName("getMemberRating() 점수 조회 위임")
    class ScoreDelegation {

        @Test
        @DisplayName("회원을 찾으면 시즌·이벤트 점수 조회에 위임하고 응답을 조립한다")
        void delegatesScoreLookup() {
            Member member = MemberFixture.regular(1L);
            when(memberRepository.findById(1L)).thenReturn(Optional.of(member));
            when(ratingV2Repository.findByMember(member)).thenReturn(Optional.of(RatingV2.createFor(member)));
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentEvent()).thenReturn(Optional.empty());

            MemberRatingInfoResponse response = adminRatingService.getMemberRating(1L, null);

            assertThat(response).isNotNull();
            assertThat(response.currentSeasonScore()).isNull();
            assertThat(response.currentEventScore()).isNull();
            // 시즌·이벤트가 없으면 점수 조회 자체를 하지 않는다. 구 코드는 null 을 그대로 넘겨
            // "season IS NULL" 로 조회하게 두었는데, 의미가 없는 질의였다.
            verify(seasonScoreV2Repository, never()).findBySeasonAndMember(any(), any());
            verify(eventScoreV2Repository, never()).findByEventAndMember(any(), any());
        }
    }
}
