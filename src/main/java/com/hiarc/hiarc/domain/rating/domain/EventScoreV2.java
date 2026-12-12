package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.semester.domain.LegacySemesterMember;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 이벤트 점수 v2 — 이벤트 × 학기 학회원 단위 점수.
 *
 * <p>참조 대상을 {@code Rating} 에서 {@link SemesterMember} 로 옮긴 이유는 {@link SeasonScoreV2} 와 같다(theta join 소멸).
 *
 * <p><b>{@link #updateRanking(Integer)} 는 v2 에서 새로 생긴다.</b> 구 {@link EventScore} 에는 {@code ranking} 필드가
 * 있는데 이를 채우는 경로가 어디에도 없어 <b>영구히 {@code null} 인 dead column</b> 이었다. v2 는 이벤트 종료 후 첫 조회에서 랭킹을
 * lazy-fill 한다.
 */
@Getter
@Entity
@Table(name = "event_score_v2")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EventScoreV2 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_score_v2_id")
    private Long id;

    private Integer score;

    private Integer ranking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "semester_member_id")
    private LegacySemesterMember semesterMember;

    @Builder(access = AccessLevel.PRIVATE)
    private EventScoreV2(Integer score, Integer ranking, Event event, LegacySemesterMember semesterMember) {
        this.score = score;
        this.ranking = ranking;
        this.event = event;
        this.semesterMember = semesterMember;
    }

    public static EventScoreV2 createFor(Event event, LegacySemesterMember semesterMember) {
        return EventScoreV2.builder()
                .score(0)
                .ranking(null)
                .event(event)
                .semesterMember(semesterMember)
                .build();
    }

    public void increaseScore(int scoreDiff) {
        this.score += scoreDiff;
    }

    /** 이벤트 종료 후 랭킹 lazy-fill 의 쓰기 지점. 구 {@link EventScore} 에는 없어 컬럼이 죽어 있었다. */
    public void updateRanking(Integer ranking) {
        this.ranking = ranking;
    }
}
