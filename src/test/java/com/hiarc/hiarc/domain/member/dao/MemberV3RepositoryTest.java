package com.hiarc.hiarc.domain.member.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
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

/**
 * {@link MemberV3Repository} 파생 쿼리 통합 테스트.
 *
 * <p>solved.ac 로그인이 의존하는 조회 — 계정 번호 조회, 대소문자 무관 핸들 조회 — 와 이메일 조회, 등급 목록 조회를 H2 로 고정한다.
 */
// MemberV3Repository 자체는 QueryDSL 을 쓰지 않지만, @DataJpaTest 가 같은 컨텍스트에 올리는
// 다른 리포지토리의 커스텀 프래그먼트가 JPAQueryFactory 를 요구하므로 함께 import 한다.
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class MemberV3RepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private MemberV3Repository memberV3Repository;

    private MemberV3 persist(String name) {
        return em.persistAndFlush(MemberFixture.regularNamed(name));
    }

    @Test
    @DisplayName("solved.ac 계정 번호로 회원을 찾는다")
    void findBySolvedAcUserId() {
        MemberV3 saved = persist("account");
        em.clear();

        assertThat(memberV3Repository.findBySolvedAcUserId(saved.getSolvedAcUserId()))
                .get()
                .extracting(MemberV3::getId)
                .isEqualTo(saved.getId());
        assertThat(memberV3Repository.findBySolvedAcUserId(-1L)).isEmpty();
    }

    @Test
    @DisplayName("핸들은 대소문자를 무시하고 조회된다")
    void findByHandleIgnoreCase() {
        persist("hong");
        em.clear();

        assertThat(memberV3Repository.findByHandleIgnoreCase("HONG_HANDLE")).isPresent();
        assertThat(memberV3Repository.findByHandleIgnoreCase("hong_handle")).isPresent();
        assertThat(memberV3Repository.findByHandleIgnoreCase("other_handle")).isEmpty();
    }

    /**
     * 정확 일치 조회를 쓰지 않는 이유를 고정한다.
     *
     * <p>solved.ac 는 핸들을 대소문자 구분 없이 받고 응답에는 정규화된 핸들을 준다. 저장된 값과 대소문자가 어긋날 때 정확 일치 조회는 예외 없이
     * {@code Optional.empty()} 를 돌려주고, 호출부는 그것을 "회원 없음" 으로 처리한다 — <b>조용한 조회 실패</b>다. DB 의 유니크 인덱스도
     * {@code lower(handle)} 축이므로 조회도 같은 축이어야 한다.
     */
    @Test
    @DisplayName("대소문자만 다른 입력도 같은 회원으로 조회된다 — 조용한 조회 실패 방지")
    void handleLookupIsCaseInsensitiveOnEveryVariant() {
        Long expectedId = persist("hong").getId();
        em.clear();

        for (String variant : List.of("hong_handle", "HONG_HANDLE", "Hong_Handle", "hOnG_hAnDlE")) {
            assertThat(memberV3Repository.findByHandleIgnoreCase(variant))
                    .as("%s 로 조회했을 때 같은 회원이 나와야 한다", variant)
                    .isPresent()
                    .get()
                    .extracting(MemberV3::getId)
                    .isEqualTo(expectedId);
        }
    }

    @Test
    @DisplayName("이메일로 회원을 조회한다")
    void findByEmail() {
        persist("mail");
        em.clear();

        assertThat(memberV3Repository.findByEmail("mail@hiarc.test")).isPresent();
        assertThat(memberV3Repository.findByEmail("absent@hiarc.test")).isEmpty();
    }

    @Test
    @DisplayName("여러 등급을 한 번에 조회한다")
    void findByMemberRoleIn() {
        MemberV3 regular = persist("regular");
        MemberV3 admin = persist("admin");
        admin.updateMemberRole(MemberRole.ADMIN);
        MemberV3 guest = persist("guest");
        guest.updateMemberRole(MemberRole.GUEST);
        em.flush();
        em.clear();

        assertThat(memberV3Repository.findByMemberRoleIn(List.of(MemberRole.REGULAR, MemberRole.ADMIN)))
                .extracting(MemberV3::getId)
                .containsExactlyInAnyOrder(regular.getId(), admin.getId());
    }
}
