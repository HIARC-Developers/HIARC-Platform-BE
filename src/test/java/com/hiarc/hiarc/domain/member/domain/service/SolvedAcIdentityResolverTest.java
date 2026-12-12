package com.hiarc.hiarc.domain.member.domain.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link SolvedAcIdentityResolver} 단위 테스트. DB 없이 규칙만 고정한다.
 *
 * <p>flush 순서와 {@code lower(handle)} 유니크 인덱스는 H2 로 확인할 수 없어 PostgreSQL 대상 테스트에서 따로 본다.
 */
class SolvedAcIdentityResolverTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 12, 12, 21, 0, 0, 0, ZoneOffset.ofHours(9));

    private final SolvedAcIdentityResolver resolver = new SolvedAcIdentityResolver();

    private static MemberV3 member(long solvedAcUserId, String handle) {
        return MemberV3.createGuestOf(new SolvedAcMemberInfo(solvedAcUserId, handle));
    }

    @Nested
    @DisplayName("같은 계정 번호의 회원이 있을 때")
    class ExistingAccount {

        @Test
        @DisplayName("그 회원을 돌려주고 핸들을 solved.ac 값으로 맞춘다")
        void syncsHandle() {
            MemberV3 owner = member(100L, "old_handle");

            MemberV3 result = resolver.claim(new SolvedAcMemberInfo(100L, "new_handle"), Optional.of(owner));

            assertThat(result).isSameAs(owner);
            assertThat(result.getHandle()).isEqualTo("new_handle");
        }

        @Test
        @DisplayName("대소문자만 바뀐 핸들도 solved.ac 값을 따른다")
        void followsCaseChange() {
            MemberV3 owner = member(100L, "hiarc");

            MemberV3 result = resolver.claim(new SolvedAcMemberInfo(100L, "HIARC"), Optional.of(owner));

            assertThat(result.getHandle()).isEqualTo("HIARC");
        }

        @Test
        @DisplayName("핸들을 넘겨줬던 회원이 다시 로그인하면 새 핸들을 받고 handle_stale_at 이 비워진다")
        void recoversReleasedHandle() {
            MemberV3 owner = member(100L, "taken");
            owner.releaseHandle(NOW);

            MemberV3 result = resolver.claim(new SolvedAcMemberInfo(100L, "renamed"), Optional.of(owner));

            assertThat(result.getHandle()).isEqualTo("renamed");
            assertThat(result.getHandleStaleAt()).isNull();
        }

        @Test
        @DisplayName("핸들이 같으면 자기 자신은 핸들을 놓지 않는다")
        void doesNotReleaseOwnHandle() {
            MemberV3 owner = member(100L, "same");

            Optional<MemberV3> released =
                    resolver.releaseHandleHeldByOthers(new SolvedAcMemberInfo(100L, "SAME"), Optional.of(owner), NOW);

            assertThat(released).isEmpty();
            assertThat(owner.getHandle()).isEqualTo("same");
            assertThat(owner.getHandleStaleAt()).isNull();
        }

        @Test
        @DisplayName("바꾼 핸들을 다른 회원이 들고 있으면 그 회원의 핸들을 비운다")
        void releasesHandleHeldByAnotherMember() {
            MemberV3 previousHolder = member(200L, "wanted");

            Optional<MemberV3> released = resolver.releaseHandleHeldByOthers(
                    new SolvedAcMemberInfo(100L, "wanted"), Optional.of(previousHolder), NOW);

            assertThat(released).containsSame(previousHolder);
            assertThat(previousHolder.getHandle()).isNull();
            assertThat(previousHolder.getHandleStaleAt()).isEqualTo(NOW);
        }
    }

    @Nested
    @DisplayName("같은 계정 번호의 회원이 없을 때")
    class NewAccount {

        @Test
        @DisplayName("게스트를 새로 만든다. 이메일은 비어 있고 가입은 끝나지 않았다")
        void createsGuest() {
            MemberV3 result = resolver.claim(new SolvedAcMemberInfo(300L, "newbie"), Optional.empty());

            assertThat(result.getId()).isNull();
            assertThat(result.getSolvedAcUserId()).isEqualTo(300L);
            assertThat(result.getHandle()).isEqualTo("newbie");
            assertThat(result.getMemberRole()).isEqualTo(MemberRole.GUEST);
            assertThat(result.getAdminRole()).isEqualTo(AdminRole.NONE);
            assertThat(result.getIsSignupCompleted()).isFalse();
            assertThat(result.getEmail()).isNull();
            assertThat(result.getEmailVerifiedAt()).isNull();
        }

        @Test
        @DisplayName("옛 핸들을 들고 있는 다른 회원이 있으면 그 회원의 핸들을 비운다")
        void releasesStaleHolder() {
            MemberV3 previousHolder = member(200L, "Recycled");

            Optional<MemberV3> released = resolver.releaseHandleHeldByOthers(
                    new SolvedAcMemberInfo(300L, "recycled"), Optional.of(previousHolder), NOW);

            assertThat(released).containsSame(previousHolder);
            assertThat(previousHolder.getHandle()).isNull();
            assertThat(previousHolder.getHandleStaleAt()).isEqualTo(NOW);
        }

        @Test
        @DisplayName("핸들을 들고 있는 회원이 없으면 아무도 핸들을 놓지 않는다")
        void nothingToRelease() {
            Optional<MemberV3> released =
                    resolver.releaseHandleHeldByOthers(new SolvedAcMemberInfo(300L, "fresh"), Optional.empty(), NOW);

            assertThat(released).isEmpty();
        }
    }
}
