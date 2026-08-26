package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.OauthProvider;
import com.hiarc.hiarc.domain.member.dto.request.UpdateIntroductionRequest;
import com.hiarc.hiarc.domain.rating.application.RatingQueryService;
import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.security.oauth2.OidcMemberInfo;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link MemberService} 단위 테스트.
 *
 * <p>OIDC 계정 매핑 4분기(§3.3)와 인증(JWT) 부재·회원 미존재·비학회원·자기소개 길이 등 가드절을 다룬다. 인증 컨텍스트는 MemberUtil 을 목킹해 대체한다.
 */
@ExtendWith(MockitoExtension.class)
class MemberServiceTest {

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private SemesterMemberRepository semesterMemberRepository;

    @Mock
    private AwardRepository awardRepository;

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private RatingQueryService ratingQueryService;

    @Mock
    private RatingV2Repository ratingV2Repository;

    @InjectMocks
    private MemberService memberService;

    @Nested
    @DisplayName("fetchOrCreateFromOidc() — 계정 매핑·재바인딩 (§3.3)")
    class FetchOrCreateFromOidc {

        private static final String SUB = "linearsolve-sub-1";
        private static final String HANDLE = "hiarc_handle";

        private Member googleMemberWithHandle(String handle) {
            Member member = MemberFixture.regular(1L, handle);
            ReflectionTestUtils.setField(member, "oauthProvider", OauthProvider.GOOGLE);
            ReflectionTestUtils.setField(member, "oauthId", "google-sub");
            return member;
        }

        @Test
        @DisplayName("① 이미 연결된 회원은 그대로 반환하고, 핸들이 달라졌으면 동기화한다")
        void alreadyLinked_syncsHandle() {
            Member linked = MemberFixture.regular(1L, "old_handle");
            when(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, SUB))
                    .thenReturn(Optional.of(linked));

            Member result = memberService.fetchOrCreateFromOidc(new OidcMemberInfo(SUB, HANDLE));

            assertThat(result).isSameAs(linked);
            assertThat(result.getLinearSolveHandle()).isEqualTo(HANDLE);
            verify(memberRepository, never()).save(any());
        }

        @Test
        @DisplayName("② 핸들이 같은 레거시 Google 회원은 LinearSolve 로 재바인딩된다")
        void legacyGoogleMember_rebinds() {
            Member legacy = googleMemberWithHandle(HANDLE);
            when(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, SUB))
                    .thenReturn(Optional.empty());
            when(memberRepository.findByLinearSolveHandleIgnoreCase(HANDLE)).thenReturn(Optional.of(legacy));

            Member result = memberService.fetchOrCreateFromOidc(new OidcMemberInfo(SUB, HANDLE));

            assertThat(result).isSameAs(legacy);
            assertThat(result.getOauthId()).isEqualTo(SUB);
            assertThat(result.getOauthProvider()).isEqualTo(OauthProvider.LINEARSOLVE);
            verify(memberRepository, never()).save(any());
        }

        @Test
        @DisplayName("③ 이미 다른 LinearSolve 계정에 연결된 핸들이면 HANDLE_ALREADY_LINKED")
        void handleOwnedByAnotherLinearSolveAccount_throws() {
            Member other = MemberFixture.regular(2L, HANDLE); // 픽스처는 LINEARSOLVE 로 생성된다
            when(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, SUB))
                    .thenReturn(Optional.empty());
            when(memberRepository.findByLinearSolveHandleIgnoreCase(HANDLE)).thenReturn(Optional.of(other));

            assertThatThrownBy(() -> memberService.fetchOrCreateFromOidc(new OidcMemberInfo(SUB, HANDLE)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.HANDLE_ALREADY_LINKED);
        }

        @Test
        @DisplayName("④ 아무것도 없으면 게스트를 생성한다 (이메일 없음)")
        void createsGuestWhenNothingMatches() {
            when(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, SUB))
                    .thenReturn(Optional.empty());
            when(memberRepository.findByLinearSolveHandleIgnoreCase(HANDLE)).thenReturn(Optional.empty());
            when(memberRepository.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Member result = memberService.fetchOrCreateFromOidc(new OidcMemberInfo(SUB, HANDLE));

            assertThat(result.getOauthId()).isEqualTo(SUB);
            assertThat(result.getOauthProvider()).isEqualTo(OauthProvider.LINEARSOLVE);
            assertThat(result.getLinearSolveHandle()).isEqualTo(HANDLE);
            assertThat(result.getEmail()).isNull();
            assertThat(result.getEmailVerifiedAt()).isNull();
        }

        @Test
        @DisplayName("④ 게스트 생성 시 RatingV2 도 함께 저장된다 — 없으면 첫 배치에서 그 회원만 조용히 누락된다")
        void createsRatingV2ForNewGuest() {
            when(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, SUB))
                    .thenReturn(Optional.empty());
            when(memberRepository.findByLinearSolveHandleIgnoreCase(HANDLE)).thenReturn(Optional.empty());
            when(memberRepository.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Member result = memberService.fetchOrCreateFromOidc(new OidcMemberInfo(SUB, HANDLE));

            ArgumentCaptor<RatingV2> captor = ArgumentCaptor.forClass(RatingV2.class);
            verify(ratingV2Repository).save(captor.capture());
            RatingV2 saved = captor.getValue();
            assertThat(saved.getMember()).isSameAs(result);
            assertThat(saved.getTier()).isEqualTo(Tier.UNRATED);
            assertThat(saved.getStatsCursorAt())
                    .as("커서 null 은 '아직 집계 전' 신호다 — 첫 배치가 학기 시작부터 집계한다")
                    .isNull();
        }

        @Test
        @DisplayName("기존 회원 경로(①②)에서는 RatingV2 를 만들지 않는다 — V10 백필이 이미 만들어 뒀다")
        void doesNotCreateRatingV2ForExistingMember() {
            Member linked = MemberFixture.regular(1L, HANDLE);
            when(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, SUB))
                    .thenReturn(Optional.of(linked));

            memberService.fetchOrCreateFromOidc(new OidcMemberInfo(SUB, HANDLE));

            verify(ratingV2Repository, never()).save(any());
        }

        @Test
        @DisplayName("handle 이 없으면(레거시 OAuth2 경로) 핸들 기반 분기를 건너뛴다")
        void nullHandleSkipsHandleLookup() {
            when(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, SUB))
                    .thenReturn(Optional.empty());
            when(memberRepository.save(any(Member.class))).thenAnswer(invocation -> invocation.getArgument(0));

            Member result = memberService.fetchOrCreateFromOidc(new OidcMemberInfo(SUB, null));

            assertThat(result.getLinearSolveHandle()).isNull();
            verify(memberRepository, never()).findByLinearSolveHandleIgnoreCase(any());
        }
    }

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
            when(memberRepository.findById(1L)).thenReturn(Optional.empty());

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
            when(memberRepository.findById(1L)).thenReturn(Optional.empty());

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
            when(memberRepository.findById(1L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberService.getMemberProfile(1L))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("학회원(REGULAR/ADMIN)이 아니면 MEMBER_NOT_REGULAR")
        void notRegular() {
            when(memberRepository.findById(1L)).thenReturn(Optional.of(MemberFixture.guest(1L)));

            assertThatThrownBy(() -> memberService.getMemberProfile(1L))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_REGULAR);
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
            Member member = MemberFixture.regular(1L);
            when(memberUtil.getCurrentMemberIdOrThrow()).thenReturn(1L);
            when(memberRepository.findById(1L)).thenReturn(Optional.of(member));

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
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle")).thenReturn(Optional.empty());

            assertThatThrownBy(() -> memberService.getMemberId("handle"))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("학회원이 아니면 MEMBER_NOT_REGULAR")
        void notRegular() {
            when(memberRepository.findByLinearSolveHandleIgnoreCase("handle"))
                    .thenReturn(Optional.of(MemberFixture.guest(1L)));

            assertThatThrownBy(() -> memberService.getMemberId("handle"))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(ErrorStatus.MEMBER_NOT_REGULAR);
        }
    }
}
