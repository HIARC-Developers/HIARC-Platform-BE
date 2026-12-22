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

/** 이메일 조회는 {@code EmailVerificationIntegrationTest} 가 실제 리포지토리로 거치므로 여기서는 제외 */
// @DataJpaTest 가 함께 올리는 다른 리포지토리의 커스텀 프래그먼트가 JPAQueryFactory 를 요구하므로 import 필요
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

    /**
     * solved.ac 는 핸들을 대소문자 구분 없이 받고 정규화된 핸들로 응답. 정확 일치 조회는 대소문자가 어긋나면 예외 없이
     * {@code Optional.empty()} 라 "회원 없음" 으로 오인됨. DB 유니크 인덱스도 {@code lower(handle)} 축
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
