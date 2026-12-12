package com.hiarc.hiarc.domain.member.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.support.fixture.LegacyFixture;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** {@link MemberDisplay} 단위 테스트. 새 회원을 먼저 보고, 없으면 구 회원을 보되 회원 번호는 비우는 규칙을 고정한다. */
class MemberDisplayTest {

    @Test
    @DisplayName("새 회원이 있으면 새 회원 정보와 회원 번호를 쓴다")
    void prefersMemberV3() {
        MemberV3 member = MemberFixture.regular(1_000_000L, "tourist");
        LegacyMember legacy = LegacyFixture.member("구회원");

        MemberDisplay display = MemberDisplay.of(member, legacy);

        assertThat(display.memberId()).isEqualTo(1_000_000L);
        assertThat(display.name()).isEqualTo(member.getName());
        assertThat(display.handle()).isEqualTo("tourist");
    }

    @Test
    @DisplayName("새 회원이 없으면 구 회원 정보를 쓰고 회원 번호는 null 이다")
    void fallsBackToLegacyWithoutId() {
        LegacyMember legacy = LegacyFixture.member("구회원");

        MemberDisplay display = MemberDisplay.of(null, legacy);

        assertThat(display.memberId()).isNull();
        assertThat(display.name()).isEqualTo("구회원");
        assertThat(display.handle()).isEqualTo("구회원_handle");
        assertThat(display.studentId()).isEqualTo(legacy.getStudentId());
    }

    @Test
    @DisplayName("둘 다 없으면 모든 값이 null 이다")
    void emptyWhenNeither() {
        MemberDisplay display = MemberDisplay.of(null, null);

        assertThat(display).isEqualTo(new MemberDisplay(null, null, null, null, null, null, null));
    }
}
