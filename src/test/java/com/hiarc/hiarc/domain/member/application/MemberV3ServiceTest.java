package com.hiarc.hiarc.domain.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.domain.member.domain.service.SolvedAcIdentityResolver;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link MemberV3Service#fetchOrCreateFromSolvedAc} 단위 테스트.
 *
 * <p>규칙 자체는 {@code SolvedAcIdentityResolverTest} 가 고정한다. 여기서는 서비스가 조회한 결과를 규칙에 넘기고, 핸들을 비운 UPDATE 를 새 핸들을
 * 쓰기 전에 flush 하는 순서를 고정한다. 순서가 뒤집히면 PostgreSQL 의 {@code ux_member_v3_handle} 이 같은 핸들 두 개를 보고 막는다.
 */
@ExtendWith(MockitoExtension.class)
class MemberV3ServiceTest {

    @Mock
    private MemberV3Repository memberV3Repository;

    private MemberV3Service service;

    @BeforeEach
    void setUp() {
        service = new MemberV3Service(memberV3Repository, new SolvedAcIdentityResolver());
        when(memberV3Repository.save(any(MemberV3.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    @DisplayName("핸들을 다른 회원이 쥐고 있으면 먼저 비우고 flush 한 뒤 새 회원을 저장한다")
    void releasesAndFlushesBeforeClaiming() {
        MemberV3 holder = MemberFixture.regular(1_000_000L, "tourist");
        SolvedAcMemberInfo info = new SolvedAcMemberInfo(555L, "tourist");
        when(memberV3Repository.findByHandleIgnoreCase("tourist")).thenReturn(Optional.of(holder));
        when(memberV3Repository.findBySolvedAcUserId(555L)).thenReturn(Optional.empty());

        MemberV3 result = service.fetchOrCreateFromSolvedAc(info);

        assertThat(holder.getHandle()).isNull();
        assertThat(holder.getHandleStaleAt()).isNotNull();
        assertThat(result.getSolvedAcUserId()).isEqualTo(555L);
        assertThat(result.getHandle()).isEqualTo("tourist");
        InOrder order = inOrder(memberV3Repository);
        order.verify(memberV3Repository).flush();
        order.verify(memberV3Repository).save(result);
    }

    @Test
    @DisplayName("자기 핸들로 다시 로그인하면 아무것도 비우지 않고 flush 하지 않는다")
    void sameAccountDoesNotFlush() {
        MemberV3 me = MemberFixture.regular(1_000_000L, "tourist");
        SolvedAcMemberInfo info = new SolvedAcMemberInfo(me.getSolvedAcUserId(), "tourist");
        when(memberV3Repository.findByHandleIgnoreCase("tourist")).thenReturn(Optional.of(me));
        when(memberV3Repository.findBySolvedAcUserId(me.getSolvedAcUserId())).thenReturn(Optional.of(me));

        MemberV3 result = service.fetchOrCreateFromSolvedAc(info);

        assertThat(result).isSameAs(me);
        assertThat(me.getHandle()).isEqualTo("tourist");
        verify(memberV3Repository, never()).flush();
    }

    @Test
    @DisplayName("처음 보는 계정이면 게스트로 만든다")
    void createsGuestForNewAccount() {
        SolvedAcMemberInfo info = new SolvedAcMemberInfo(777L, "newbie");
        when(memberV3Repository.findByHandleIgnoreCase("newbie")).thenReturn(Optional.empty());
        when(memberV3Repository.findBySolvedAcUserId(777L)).thenReturn(Optional.empty());

        MemberV3 result = service.fetchOrCreateFromSolvedAc(info);

        assertThat(result.getSolvedAcUserId()).isEqualTo(777L);
        assertThat(result.getIsSignupCompleted()).isFalse();
        verify(memberV3Repository, never()).flush();
    }
}
