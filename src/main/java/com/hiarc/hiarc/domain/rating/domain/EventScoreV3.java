package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** 이벤트 점수(이벤트 × 학기 학회원 단위). 랭킹은 이벤트가 끝난 뒤 첫 조회에서 채움 */
@Getter
@Entity
@Table(name = "event_score_v3")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EventScoreV3 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_score_v3_id")
    private Long id;

    @Column(nullable = false)
    private Integer score;

    private Integer ranking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "semester_member_v3_id", nullable = false)
    private SemesterMemberV3 semesterMember;

    @Builder(access = AccessLevel.PRIVATE)
    private EventScoreV3(Integer score, Integer ranking, Event event, SemesterMemberV3 semesterMember) {
        this.score = score;
        this.ranking = ranking;
        this.event = event;
        this.semesterMember = semesterMember;
    }

    public static EventScoreV3 createFor(Event event, SemesterMemberV3 semesterMember) {
        return EventScoreV3.builder()
                .score(0)
                .event(event)
                .semesterMember(semesterMember)
                .build();
    }

    public void increaseScore(int points) {
        this.score += points;
    }

    public void updateRanking(Integer ranking) {
        this.ranking = ranking;
    }
}
