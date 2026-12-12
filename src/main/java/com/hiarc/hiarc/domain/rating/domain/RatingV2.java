package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.member.domain.LegacyMember;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import jakarta.persistence.*;
import java.time.OffsetDateTime;
import lombok.*;

/**
 * 레이팅 v2 — LinearSolve 기간 증분 집계 기준 회원 레이팅.
 *
 * <p>구 {@link Rating} 과의 차이는 세 가지다.
 *
 * <ol>
 *   <li><b>{@code member_id} FK 를 이쪽이 소유한다.</b> 구조는 {@code Member.rating} 단방향이라 랭킹 쿼리가 theta join 을 써야 했다.
 *       역참조가 생기면서 전부 path join 이 된다.
 *   <li><b>누적 스냅샷({@code Solved})을 갖지 않는다.</b> LinearSolve 가 기간 증분을 주므로 "이전 스냅샷과의 diff" 를 계산할 이유가 없다.
 *   <li><b>{@link #statsCursorAt} 커서를 갖는다.</b> 구 코드의 생애 1회 초기화 래치({@code isSolvedUpdatable} /
 *       {@code isTierUpdatable})를 대체한다. 래치는 한 번 켜지면 영구히 켜져 있어, 한 학기 쉬었다 돌아온 회원의 비활동 기간 전량이 복귀 첫 틱에
 *       점수로 들어갔다. 커서는 "어디까지 집계했는가" 를 기록하므로 그 구멍이 닫힌다.
 * </ol>
 *
 * <p>테이블명을 {@code @Table} 로 명시한 이유: Hibernate 암묵 네이밍({@code CamelCaseToUnderscoresNamingStrategy})은 대문자 뒤가
 * 숫자면 언더스코어를 넣지 않아 {@code RatingV2} → {@code ratingv2} 가 된다. 마이그레이션이 만드는 이름은 {@code rating_v2} 다.
 *
 * <p>{@code currentServiceDate()} / {@code calculateServiceDate()} 는 구 {@link Rating} 에 그대로 둔다 — 06:00 일일 초기화
 * 크론이 계속 쓰는 규칙이고, v2 가 별도로 복제하면 두 벌이 갈라진다.
 */
@Getter
@Entity
@Table(name = "rating_v2")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RatingV2 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rating_v2_id")
    private Long id;

    /** 소유 회원. v2 는 이쪽이 FK 를 갖는다(1:1). */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private LegacyMember member;

    @Enumerated(EnumType.STRING)
    private Tier tier;

    /**
     * 현재 디비전. 평시에는 티어를 따라가지만({@link #updateTierAndDivision}), <b>시즌 중에는 시즌 스냅샷
     * ({@code SeasonScoreV2.division})에 동결</b>된다({@link #updateTierWithFrozenDivision}) — 디비전은 시즌 동안
     * 바뀌면 안 된다.
     */
    @Enumerated(EnumType.STRING)
    private Division division;

    @Embedded
    private Streak streak;

    private Integer totalScore;

    private Integer dailyScore;

    /**
     * LinearSolve {@code solved-stats} 집계를 마친 시각(반개구간 {@code [from, to)} 의 {@code to}).
     *
     * <p>{@code null} 이면 아직 한 번도 집계하지 않은 회원이다 — 첫 배치가 <b>현재 학기 시작 시각</b>부터 집계한다.
     *
     * <p><b>반영이 성공한 회원만 전진시킨다.</b> 호출이 실패하면 커서를 그대로 두어 다음 틱에 재시도된다. 명세 §4.2 가 "재조회해도 값이 불변" 을
     * 보장하므로 재시도가 안전하다.
     */
    private OffsetDateTime statsCursorAt;

    @Builder(access = AccessLevel.PRIVATE)
    private RatingV2(
            LegacyMember member,
            Tier tier,
            Division division,
            Streak streak,
            Integer totalScore,
            Integer dailyScore,
            OffsetDateTime statsCursorAt) {
        this.member = member;
        this.tier = tier;
        this.division = division;
        this.streak = streak;
        this.totalScore = totalScore;
        this.dailyScore = dailyScore;
        this.statsCursorAt = statsCursorAt;
    }

    /**
     * 신규 회원의 초기 레이팅.
     *
     * <p>커서는 {@code null} 로 시작한다. 첫 배치가 학기 시작부터 집계하도록 하는 신호다.
     */
    public static RatingV2 createFor(LegacyMember member) {
        return RatingV2.builder()
                .member(member)
                .tier(Tier.UNRATED)
                .division(Division.DIV_3)
                .streak(Streak.createEmptyStreak())
                .totalScore(0)
                .dailyScore(0)
                .statsCursorAt(null)
                .build();
    }

    /** 구 {@code Rating#increaseScore} 와 동일하다 — 일일 임계 도달 시 스트릭을 완성한다. */
    public void increaseScore(int scoreDiff) {
        this.dailyScore += scoreDiff;
        this.totalScore += scoreDiff;

        if (this.dailyScore >= this.getRequireScoreForDailyStreak()) {
            this.streak.completeDailyStreak();
        }
    }

    /**
     * 디비전 판정은 {@link Tier#toDivision()} 한 벌만 쓴다(이슈 1 통합분). <b>시즌 중에는 이 메서드를 쓰면 안 된다</b> —
     * {@link #updateTierWithFrozenDivision(Tier, Division)} 로 디비전을 동결한다.
     */
    public void updateTierAndDivision(Tier tier) {
        this.tier = tier;
        this.division = tier.toDivision();
    }

    /**
     * 시즌 중 경로 — 티어만 갱신하고 디비전은 시즌 스냅샷 값으로 동결한다.
     *
     * <p>시즌 내내 라이브 디비전과 스냅샷({@code SeasonScoreV2.division})이 같은 값을 가리키게 하는 동기화이기도 하다. 시즌이
     * 끝나면 다음 틱부터 {@link #updateTierAndDivision(Tier)} 가 티어 기준으로 따라잡는다.
     *
     * @param seasonDivision 시즌 스냅샷 디비전. {@code null} 이면(아직 확정 전) 기존 디비전을 유지한다 — NOT NULL 컬럼을
     *     비우지 않기 위한 방어다.
     */
    public void updateTierWithFrozenDivision(Tier tier, Division seasonDivision) {
        this.tier = tier;
        if (seasonDivision != null) {
            this.division = seasonDivision;
        }
    }

    public int getRequireScoreForDailyStreak() {
        if (tier.getLevel() >= Tier.PLATINUM_5.getLevel()) {
            return Tier.GOLD_5.getTierRating();
        } else if (tier.getLevel() >= Tier.GOLD_5.getLevel()) {
            return Tier.SILVER_5.getTierRating();
        } else {
            return Tier.BRONZE_5.getTierRating(); // UNRATED, BRONZE_5 레이팅 동일 -> BRONZE_5 로 표기
        }
    }

    /**
     * 커서를 전진시킨다.
     *
     * <p><b>후퇴하지 않는다.</b> 배치가 윈도를 순차 처리하는 도중 응답이 뒤섞이거나, 이미 더 멀리 간 커서에 오래된 윈도 끝이 들어오는 경우에도 같은 구간을
     * 두 번 집계하지 않게 하는 방어다.
     */
    public void advanceCursorTo(OffsetDateTime windowEnd) {
        if (windowEnd == null) {
            return;
        }
        if (this.statsCursorAt == null || this.statsCursorAt.isBefore(windowEnd)) {
            this.statsCursorAt = windowEnd;
        }
    }
}
