package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 시즌 점수(#197) — 시즌 × 학기 학회원 단위. 테이블은 {@code season_score_v3}(V18)이다.
 *
 * <p>구 {@code season_score_v2} 테이블과 규칙이 같고 참조만 {@link SemesterMemberV3} 로 바뀌었다. {@code (season_id, semester_member_v3_id)}
 * 유니크라 한 시즌에 학회원당 한 행이다.
 */
@Getter
@Entity
@Table(name = "season_score_v3")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SeasonScoreV3 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "season_score_v3_id")
    private Long id;

    @Column(nullable = false)
    private Integer score;

    /**
     * 아카이빙용 디비전. 시즌 시작 시점 스냅샷이며 한 번 정해지면 바뀌지 않는다.
     *
     * <p>만들 때는 {@code null} 이고 {@link #updateDivision(Tier)} 의 첫 호출만 값을 정한다. 관리자가 시즌을 열며 미리 만든 행도 그 회원의 첫
     * 갱신에서 방금 관측한 티어로 정해진다.
     */
    @Enumerated(EnumType.STRING)
    private Division division;

    private Integer ranking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "season_id", nullable = false)
    private Season season;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_member_v3_id", nullable = false)
    private SemesterMemberV3 semesterMember;

    @Builder(access = AccessLevel.PRIVATE)
    private SeasonScoreV3(
            Integer score, Division division, Integer ranking, Season season, SemesterMemberV3 semesterMember) {
        this.score = score;
        this.division = division;
        this.ranking = ranking;
        this.season = season;
        this.semesterMember = semesterMember;
    }

    /** 점수 0, 랭킹·디비전 미정 상태로 만든다. */
    public static SeasonScoreV3 createFor(Season season, SemesterMemberV3 semesterMember) {
        return SeasonScoreV3.builder()
                .score(0)
                .season(season)
                .semesterMember(semesterMember)
                .build();
    }

    /** 디비전을 정한다. 이미 정해진 값은 덮어쓰지 않는다. 시즌 시작 시점 스냅샷이라는 불변 조건을 엔티티가 직접 지킨다. */
    public void updateDivision(Tier tier) {
        if (this.division != null) {
            return;
        }
        this.division = tier.toDivision();
    }

    public void increaseScore(int points) {
        this.score += points;
    }

    public void updateRanking(Integer ranking) {
        this.ranking = ranking;
    }
}
