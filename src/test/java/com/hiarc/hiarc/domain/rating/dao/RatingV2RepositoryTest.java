package com.hiarc.hiarc.domain.rating.dao;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.domain.RatingV2;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.config.QueryDslConfig;
import com.hiarc.hiarc.support.EntityPersister;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/**
 * {@link RatingV2Repository} 조회 메서드 통합 테스트.
 *
 * <p>여기서 고정하려는 것은 <b>매핑이 실제로 성립하는지</b>다 — {@code RatingV2} 가 {@code member_id} FK 를 소유하는 방향이 맞는지,
 * 핸들 조회가 {@code member} 를 거쳐 대소문자 무관으로 되는지.
 */
@DataJpaTest
@Import(QueryDslConfig.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class RatingV2RepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private RatingV2Repository ratingV2Repository;

    @Test
    @DisplayName("회원으로 레이팅을 찾는다")
    void findsByMember() {
        Member member = EntityPersister.member(em, "회원", Tier.GOLD_5, 0);
        EntityPersister.ratingV2(em, member, Tier.GOLD_3, 120);
        em.clear();

        RatingV2 found = ratingV2Repository.findByMember(member).orElseThrow();

        assertThat(found.getTier()).isEqualTo(Tier.GOLD_3);
        assertThat(found.getTotalScore()).isEqualTo(120);
    }

    @Test
    @DisplayName("레이팅이 없는 회원이면 비어 있다")
    void returnsEmptyWhenAbsent() {
        Member member = EntityPersister.member(em, "레이팅없음", Tier.GOLD_5, 0);
        em.clear();

        assertThat(ratingV2Repository.findByMember(member)).isEmpty();
    }

    @Test
    @DisplayName("핸들 대소문자가 달라도 찾는다 — LinearSolve 응답의 정규화 핸들을 되매기는 경로다")
    void findsByHandleIgnoringCase() {
        Member member = EntityPersister.member(em, "handleowner", Tier.SILVER_1, 0);
        EntityPersister.ratingV2(em, member, Tier.SILVER_1, 30);
        em.clear();

        // 픽스처가 부여하는 핸들은 "handleowner_handle" 이다.
        assertThat(ratingV2Repository.findByMemberLinearSolveHandleIgnoreCase("HANDLEOWNER_HANDLE"))
                .isPresent();
        assertThat(ratingV2Repository.findByMemberLinearSolveHandleIgnoreCase("handleowner_handle"))
                .isPresent();
    }

    @Test
    @DisplayName("존재하지 않는 핸들이면 비어 있다")
    void returnsEmptyForUnknownHandle() {
        assertThat(ratingV2Repository.findByMemberLinearSolveHandleIgnoreCase("없는핸들"))
                .isEmpty();
    }

    @Test
    @DisplayName("회원 목록으로 레이팅을 한 번에 읽는다 — 배치가 쓰는 경로다")
    void findsAllByMemberIn() {
        Member a = EntityPersister.member(em, "회원A", Tier.GOLD_5, 0);
        Member b = EntityPersister.member(em, "회원B", Tier.GOLD_5, 0);
        Member c = EntityPersister.member(em, "회원C", Tier.GOLD_5, 0);
        EntityPersister.ratingV2(em, a, Tier.GOLD_5, 10);
        EntityPersister.ratingV2(em, b, Tier.GOLD_4, 20);
        EntityPersister.ratingV2(em, c, Tier.GOLD_3, 30);
        em.clear();

        List<RatingV2> found = ratingV2Repository.findAllByMemberIn(List.of(a, b));

        assertThat(found).hasSize(2).extracting(RatingV2::getTotalScore).containsExactlyInAnyOrder(10, 20);
    }

    @Test
    @DisplayName("커서는 저장·조회를 왕복해도 보존된다")
    void persistsCursor() {
        Member member = EntityPersister.member(em, "커서회원", Tier.GOLD_5, 0);
        RatingV2 rating = EntityPersister.ratingV2(em, member, Tier.GOLD_5, 0);
        var cursor = java.time.OffsetDateTime.now().minusHours(1);
        rating.advanceCursorTo(cursor);
        em.flush();
        em.clear();

        RatingV2 found = ratingV2Repository.findByMember(member).orElseThrow();

        assertThat(found.getStatsCursorAt()).isNotNull();
        assertThat(found.getStatsCursorAt().toInstant()).isEqualTo(cursor.toInstant());
    }
}
