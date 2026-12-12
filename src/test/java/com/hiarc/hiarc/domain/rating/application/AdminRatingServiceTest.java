package com.hiarc.hiarc.domain.rating.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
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

/** {@link AdminRatingService} 회원 레이팅 조회 단위 테스트. */
@ExtendWith(MockitoExtension.class)
class AdminRatingServiceTest {

    @Mock
    private MemberV3Repository memberV3Repository;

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

        /** 새 회원의 레이팅은 #197 이 만든다. 핸들이 같은 구 회원의 레이팅을 끌어오지 않는다. */
        @Test
        @DisplayName("회원을 찾아도 새 레이팅이 생기기 전이므로 RATING_NOT_FOUND")
        void ratingNotYetAvailable() {
            when(memberV3Repository.findByHandleIgnoreCase("hiarc"))
                    .thenReturn(Optional.of(MemberFixture.regular(1_000_000L, "hiarc")));

            assertCode(() -> adminRatingService.getMemberRating(null, "hiarc"), ErrorStatus.RATING_NOT_FOUND);
        }
    }
}
