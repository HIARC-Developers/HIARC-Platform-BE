package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * solved.ac 풀이 기록으로 갱신하는 회원 레이팅(#197). 테이블은 {@code rating_v3}(V18)이다.
 *
 * <p>점수 규칙(디비전 동결, 일일 점수, 스트릭)은 구 {@code rating_v2} 시절 규칙을 그대로 옮겼다. 달라진 것은 갱신 상태다. 기간 집계 커서
 * ({@code rating_v2.stats_cursor_at}) 대신 solved.ac 의 푼 문제 수({@link #lastSolvedCount})와 풀이 피드 커서({@link #feedCursorEventId})를 둔다.
 *
 * <p>회원 한 명의 레이팅 안에서 끝나는 규칙만 여기에 둔다. 시즌·이벤트 점수와 함께 보는 계산(이벤트 배율, 점수 분배)은 {@code
 * SolvedProblemScoringPolicy} 가 맡는다.
 *
 * <p>테이블명을 {@code @Table} 로 적는 이유: Hibernate 암묵 네이밍({@code CamelCaseToUnderscoresNamingStrategy})은 대문자 뒤가
 * 숫자면 언더스코어를 넣지 않아 {@code RatingV3} 를 {@code ratingv3} 로 만든다.
 */
@Getter
@Entity
@Table(name = "rating_v3")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RatingV3 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rating_v3_id")
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_v3_id", nullable = false, unique = true)
    private MemberV3 member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Tier tier;

    /** 평시에는 티어를 따르고, 시즌 중에는 시즌 점수의 디비전 스냅샷에 고정({@link #updateTier}) */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Division division;

    @Embedded
    private Streak streak;

    @Column(nullable = false)
    private Integer totalScore;

    @Column(nullable = false)
    private Integer dailyScore;

    /** 지난번 {@code GET /users/{handle}} 의 {@code solvedCount}. 아직 관측한 적 없는 회원이면 {@code null} */
    private Integer lastSolvedCount;

    /** 마지막으로 반영한 풀이 피드 이벤트 id. 다음 갱신은 이 이벤트까지만 거슬러 읽음 */
    private Long feedCursorEventId;

    private OffsetDateTime feedCursorAt;

    /** 마지막으로 갱신을 마친 시각. 반영할 것이 없던 회원도 갱신 */
    private OffsetDateTime lastRefreshedAt;

    @Builder(access = AccessLevel.PRIVATE)
    private RatingV3(
            MemberV3 member, Tier tier, Division division, Streak streak, Integer totalScore, Integer dailyScore) {
        this.member = member;
        this.tier = tier;
        this.division = division;
        this.streak = streak;
        this.totalScore = totalScore;
        this.dailyScore = dailyScore;
    }

    /** 갱신 상태가 모두 비어 있어, 첫 갱신은 피드를 반영 하한까지 조회 */
    public static RatingV3 createFor(MemberV3 member) {
        return RatingV3.builder()
                .member(member)
                .tier(Tier.UNRATED)
                .division(Division.DIV_3)
                .streak(Streak.createEmptyStreak())
                .totalScore(0)
                .dailyScore(0)
                .build();
    }

    /**
     * 디비전은 시즌 중에 바뀌면 안 되므로 시즌 스냅샷에 고정. 시즌이 끝나면 첫 갱신에서 티어 기준으로 복귀
     *
     * @param seasonDivision 진행 중인 시즌의 디비전 스냅샷. 시즌이 아니면 {@code null}
     */
    public void updateTier(Tier tier, Division seasonDivision) {
        this.tier = tier;
        this.division = seasonDivision != null ? seasonDivision : tier.toDivision();
    }

    public void increaseScore(int points) {
        this.dailyScore += points;
        this.totalScore += points;

        if (this.dailyScore >= getRequireScoreForDailyStreak()) {
            this.streak.completeDailyStreak();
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
     * 푼 문제 수가 지난번과 같으면 피드 읽기 생략 가능. 처음 관측하는 회원({@code lastSolvedCount} 가 {@code null})은
     * 반영 하한까지 피드를 읽어야 하므로 같지 않은 것으로 처리
     */
    public boolean isSolvedCountUnchanged(int solvedCount) {
        return lastSolvedCount != null && lastSolvedCount == solvedCount;
    }

    /** 이미 반영한 구간을 다시 읽지 않도록, 지금 커서보다 앞선 이벤트로는 되돌리지 않음 */
    public void moveFeedCursor(long eventId, OffsetDateTime occurredAt) {
        if (feedCursorEventId != null && feedCursorEventId >= eventId) {
            return;
        }
        this.feedCursorEventId = eventId;
        this.feedCursorAt = occurredAt;
    }

    public void observeSolvedCount(int solvedCount) {
        this.lastSolvedCount = solvedCount;
    }

    public void markRefreshed(OffsetDateTime refreshedAt) {
        this.lastRefreshedAt = refreshedAt;
    }
}
