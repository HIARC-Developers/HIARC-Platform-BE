package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.dto.MemberRatingDto;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberProfileResponse;
import com.hiarc.hiarc.domain.rating.application.RatingQueryService;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.RatingV3;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.dto.StreakInfoDto;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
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
 * {@link MemberService} 단위 테스트.
 *
 * <p>인증(JWT) 부재·회원 미존재·비학회원·자기소개 길이 등 가드절과 새 레이팅이 생기기 전의 프로필 모양을 다룬다. 인증 컨텍스트는 MemberUtil 을
 * 목킹해 대체한다. solved.ac 로그인 시 회원을 찾거나 만드는 규칙은 {@code MemberV3ServiceTest}·{@code SolvedAcIdentityResolverTest} 가
 * 다룬다.
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberV3Repository memberV3Repository;

    @Mock
    private AwardRepository awardRepository;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private RatingQueryService ratingQueryService;

    @InjectMocks
    private MemberService memberService;

    @Nested
    @DisplayName("getMyProfile() / getMySignupInfo()")
    class MyInfo {

        @Test
        @DisplayName("getMyProfile - 인증 정보가 없으면 JWT_TOKEN_MISSING")
        void myProfile_noAuth() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> memberService.getMyProfile())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("getMyProfile - 회원이 없으면 MEMBER_NOT_FOUND")
        void myProfile_memberNotFound() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberService.getMyProfile())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("getMySignupInfo - 인증 정보가 없으면 JWT_TOKEN_MISSING")
        void signupInfo_noAuth() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> memberService.getMySignupInfo())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("getMySignupInfo - 회원이 없으면 MEMBER_NOT_FOUND")
        void signupInfo_memberNotFound() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberService.getMySignupInfo())
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("getMemberProfile()")
    class GetMemberProfile {

        @Test
        @DisplayName("회원이 없으면 MEMBER_NOT_FOUND")
        void memberNotFound() {
            when(memberV3Repository.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberService.getMemberProfile(1L))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("학회원(REGULAR/ADMIN)이 아니면 MEMBER_NOT_REGULAR")
        void notRegular() {
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(MemberFixture.guest(1L)));

            assertThatThrownBy(() -> memberService.getMemberProfile(1L))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_REGULAR);
        }

        /** 갱신 큐가 아직 처리하지 않은 회원은 빈 레이팅 블록으로 응답한다. 구 rating_v2 를 읽지 않는다. */
        @Test
        @DisplayName("레이팅이 생기기 전에는 디비전·티어가 비고 점수는 0이다")
        void emptyRatingBlock() {
            MemberV3 member = MemberFixture.regular(1L, "hiarc");
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(member));
            when(awardRepository.findByMemberId(1L)).thenReturn(List.of());
            when(ratingQueryService.findRating(member)).thenReturn(Optional.empty());
            when(ratingQueryService.getCurrentSeason()).thenReturn(Optional.empty());

            MemberProfileResponse profile = memberService.getMemberProfile(1L);

            assertThat(profile.handle()).isEqualTo("hiarc");
            assertThat(profile.division()).isNull();
            assertThat(profile.tier()).isNull();
            assertThat(profile.rating().totalScore()).isZero();
            assertThat(profile.rating().records()).isEmpty();
            assertThat(profile.streak().currentTotalStreak()).isZero();
            assertThat(profile.award()).isEmpty();
        }

        @Test
        @DisplayName("레이팅이 있으면 디비전·티어와 레이팅 블록을 채운다")
        void filledRatingBlock() {
            MemberV3 member = MemberFixture.regular(1L, "hiarc");
            RatingV3 rating = RatingV3.createFor(member);
            rating.updateTier(Tier.PLATINUM_3, null);
            MemberRatingDto ratingDto = new MemberRatingDto(null, 40, 12, List.of());
            StreakInfoDto streakDto = StreakInfoDto.of(rating.getStreak(), null);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(member));
            when(awardRepository.findByMemberId(1L)).thenReturn(List.of());
            when(ratingQueryService.findRating(member)).thenReturn(Optional.of(rating));
            when(ratingQueryService.getMemberRatingDto(rating)).thenReturn(ratingDto);
            when(ratingQueryService.getStreakInfoDto(rating)).thenReturn(streakDto);

            MemberProfileResponse profile = memberService.getMemberProfile(1L);

            assertThat(profile.division()).isEqualTo(Division.DIV_1);
            assertThat(profile.tier()).isEqualTo(Tier.PLATINUM_3);
            assertThat(profile.rating()).isSameAs(ratingDto);
            assertThat(profile.streak()).isSameAs(streakDto);
        }
    }

    @Nested
    @DisplayName("updateIntroduction()")
    class UpdateIntroduction {

        @Test
        @DisplayName("인증 정보가 없으면 JWT_TOKEN_MISSING")
        void noAuth() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> memberService.updateIntroduction(new UpdateIntroductionRequest("소개")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }

        @Test
        @DisplayName("자기소개가 42자를 초과하면 INVALID_MEMBER_INFO")
        void tooLong() {
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);

            assertThatThrownBy(() -> memberService.updateIntroduction(new UpdateIntroductionRequest("가".repeat(43))))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.INVALID_MEMBER_INFO);
        }

        @Test
        @DisplayName("정상 요청이면 자기소개가 갱신된다")
        void success() {
            MemberV3 member = MemberFixture.regular(1L);
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberV3Repository.findById(1L)).thenReturn(Optional.of(member));

            memberService.updateIntroduction(new UpdateIntroductionRequest("반갑습니다"));

            assertThat(member.getIntroduction()).isEqualTo("반갑습니다");
        }
    }

    @Nested
    @DisplayName("getMemberId()")
    class GetMemberId {

        @Test
        @DisplayName("handle에 해당하는 회원이 없으면 MEMBER_NOT_FOUND")
        void notFound() {
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberService.getMemberId("handle"))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("학회원이 아니면 MEMBER_NOT_REGULAR")
        void notRegular() {
            when(memberV3Repository.findByHandleIgnoreCase("handle")).thenReturn(Optional.of(MemberFixture.guest(1L)));

            assertThatThrownBy(() -> memberService.getMemberId("handle"))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_REGULAR);
        }
    }
}
