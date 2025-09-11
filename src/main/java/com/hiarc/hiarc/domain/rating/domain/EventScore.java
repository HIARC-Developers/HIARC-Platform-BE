package com.hiarc.hiarc.domain.rating.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EventScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "event_score_id")
    private Long id;

    private Integer score;

    private Integer ranking;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id")
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rating_id")
    private Rating rating;

    @Builder(access = AccessLevel.PRIVATE)
    private EventScore(Integer score, Integer ranking, Event event, Rating rating) {
        this.score = score;
        this.ranking = ranking;
        this.event = event;
        this.rating = rating;
    }

    public static EventScore createEventScore(Event event, Rating rating) {
        return EventScore.builder().score(0).event(event).rating(rating).build();
    }

    public void increaseScore(int scoreDiff) {
        this.score += scoreDiff;
    }
}
