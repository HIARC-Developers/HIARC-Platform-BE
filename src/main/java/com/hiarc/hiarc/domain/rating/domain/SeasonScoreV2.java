package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import jakarta.persistence.*;
import lombok.*;

/**
 * 시즌 점수 v2 — 시즌 × 학기 학회원 단위 점수.
 *
 * <p>구 {@link SeasonScore} 와의 차이는 <b>참조 대상</b> 하나다. 구 엔티티는 {@code Rating} 을 참조해, 랭킹 쿼리가 "이 점수의 회원이 그
 * 학기에 승인된 학회원인가" 를 확인하려면 {@code member.rating = rating} 이라는 <b>FK 역방향 theta join</b> 을 거쳐야 했다. v2 는
 * {@link SemesterMember} 를 직접 참조하므로 그 조인이 전부 path join 이 되고, "그 학기의 학회원인가" 조건 자체가 FK 로 이미 보장된다.
 *
 * <p>테이블명을 {@code @Table} 로 명시한 이유는 {@link RatingV2} 와 같다 — 암묵 네이밍은 {@code SeasonScoreV2} 를
 * {@code season_scorev2} 로 만든다.
 */
@Getter
@Entity
@Table(name = "season_score_v2")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeasonScoreV2 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "season_score_v2_id")
    private Long id;

    private Integer score;

    /**
     * 아카이빙용 디비전. <b>시즌 시작 시점 스냅샷이며 이후 불변</b>이다(구 {@link SeasonScore} 의 불변 조건을 그대로 유지한다).
     *
     * <p>생성 시점에는 {@code null} 이고 {@link #updateDivision(Tier)} 로 <b>한 번만</b> 설정한다. 한 번만이라는 것은
     * <b>호출자의 책임</b>이다 — 여기서 두 번째 호출을 막지 않는 이유는, 관리자 일괄 생성이 티어 관측보다 먼저 일어날 수 있어 "먼저 넣은 값이 곧 옳은 값"
     * 이라고 단정할 수 없기 때문이다. 구 코드도 일괄 생성 직후 첫 티어 관측이 값을 덮어썼다.
     */
    @Enumerated(EnumType.STRING)
    private Division division;

    private Integer ranking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "season_id")
    private Season season;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_member_id")
    private SemesterMember semesterMember;

    @Builder(access = AccessLevel.PRIVATE)
    private SeasonScoreV2(
            Integer score, Division division, Integer ranking, Season season, SemesterMember semesterMember) {
        this.score = score;
        this.division = division;
        this.ranking = ranking;
        this.season = season;
        this.semesterMember = semesterMember;
    }

    /** 점수 0, 랭킹·디비전 미정 상태로 만든다. 디비전은 {@link #updateDivision(Tier)} 로 따로 넣는다. */
    public static SeasonScoreV2 createFor(Season season, SemesterMember semesterMember) {
        return SeasonScoreV2.builder()
                .score(0)
                .division(null)
                .ranking(null)
                .season(season)
                .semesterMember(semesterMember)
                .build();
    }

    /** 디비전 판정은 {@link Tier#toDivision()} 한 벌만 쓴다(이슈 1 통합분). */
    public void updateDivision(Tier tier) {
        this.division = tier.toDivision();
    }

    public void increaseScore(int scoreDiff) {
        this.score += scoreDiff;
    }

    public void updateRanking(Integer ranking) {
        this.ranking = ranking;
    }
}
