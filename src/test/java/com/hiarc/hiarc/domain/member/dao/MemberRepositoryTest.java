package com.hiarc.hiarc.domain.member.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.domain.OauthProvider;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link MemberRepository} 파생 쿼리 통합 테스트.
 *
 * <p>OIDC 계정 매핑(§3.3)이 의존하는 세 조회 — (provider, sub) 복합 조회, 대소문자 무관 핸들 조회, 이메일 조회 — 를 H2 로 고정한다.
 */
// MemberRepository 자체는 QueryDSL 을 쓰지 않지만, @DataJpaTest 가 같은 컨텍스트에 올리는
// 다른 리포지토리의 커스텀 프래그먼트가 JPAQueryFactory 를 요구하므로 함께 import 한다.
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MemberRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private MemberRepository memberRepository;

    /** 픽스처는 LINEARSOLVE 로 생성되므로, 레거시 계정은 provider 를 직접 되돌려 만든다. */
    private Member persistGoogleMember(String name) {
        Member member = MemberFixture.regularNamed(name);
        ReflectionTestUtils.setField(member, "oauthProvider", OauthProvider.GOOGLE);
        return em.persistAndFlush(member);
    }

    private Member persistLinearSolveMember(String name) {
        return em.persistAndFlush(MemberFixture.regularNamed(name));
    }

    @Test
    @DisplayName("provider와 sub가 모두 일치해야 조회된다")
    void findByOauthProviderAndOauthId_matchesBoth() {
        persistLinearSolveMember("linear");
        em.clear();

        assertThat(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, "oauth-linear"))
                .isPresent();
    }

    @Test
    @DisplayName("sub가 같아도 provider가 다르면 조회되지 않는다")
    void findByOauthProviderAndOauthId_providerMismatch() {
        persistGoogleMember("legacy");
        em.clear();

        assertThat(memberRepository.findByOauthProviderAndOauthId(OauthProvider.LINEARSOLVE, "oauth-legacy"))
                .isEmpty();
        assertThat(memberRepository.findByOauthProviderAndOauthId(OauthProvider.GOOGLE, "oauth-legacy"))
                .isPresent();
    }

    @Test
    @DisplayName("핸들은 대소문자를 무시하고 조회된다")
    void findByLinearSolveHandleIgnoreCase() {
        persistLinearSolveMember("hong");
        em.clear();

        assertThat(memberRepository.findByLinearSolveHandleIgnoreCase("HONG_HANDLE"))
                .isPresent();
        assertThat(memberRepository.findByLinearSolveHandleIgnoreCase("hong_handle"))
                .isPresent();
        assertThat(memberRepository.findByLinearSolveHandleIgnoreCase("other_handle"))
                .isEmpty();
    }

    /**
     * 정확 일치 조회를 삭제한 이유를 고정한다(부록 A D15).
     *
     * <p>LinearSolve 는 응답에 <b>정규화된 핸들</b>을 준다. 저장된 값과 대소문자가 어긋나면 정확 일치 조회는 예외 없이
     * {@code Optional.empty()} 를 돌려주고, 호출부는 그것을 "회원 없음" 으로 처리한다 — <b>조용한 조회 실패</b>다.
     * 대소문자만 다른 입력에도 같은 회원이 나와야 그 실패 모드가 생기지 않는다.
     *
     * <p>이 테스트가 깨진다면 누군가 정확 일치 조회를 되살렸다는 뜻이다.
     */
    @Test
    @DisplayName("대소문자만 다른 입력도 같은 회원으로 조회된다 — 조용한 조회 실패 방지")
    void handleLookupIsCaseInsensitiveOnEveryVariant() {
        persistLinearSolveMember("hong");
        em.clear();

        Long expectedId = memberRepository
                .findByLinearSolveHandleIgnoreCase("hong_handle")
                .orElseThrow()
                .getId();

        for (String variant : List.of("hong_handle", "HONG_HANDLE", "Hong_Handle", "hOnG_hAnDlE")) {
            assertThat(memberRepository.findByLinearSolveHandleIgnoreCase(variant))
                    .as("%s 로 조회했을 때 같은 회원이 나와야 한다", variant)
                    .isPresent()
                    .get()
                    .extracting(Member::getId)
                    .isEqualTo(expectedId);
        }
    }

    @Test
    @DisplayName("이메일로 회원을 조회한다")
    void findByEmail() {
        persistLinearSolveMember("mail");
        em.clear();

        assertThat(memberRepository.findByEmail("mail@hiarc.test")).isPresent();
        assertThat(memberRepository.findByEmail("absent@hiarc.test")).isEmpty();
    }
}
