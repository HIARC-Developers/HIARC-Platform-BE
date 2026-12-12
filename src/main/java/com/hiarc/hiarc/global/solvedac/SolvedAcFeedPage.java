package com.hiarc.hiarc.global.solvedac;

import java.util.List;

/**
 * 활동 피드 한 페이지. 최신순이다.
 *
 * @param nextCursor 다음 페이지의 {@code before}. 마지막 페이지면 {@code null}
 */
public record SolvedAcFeedPage(List<SolvedAcFeedEvent> events, String nextCursor) {

    public SolvedAcFeedPage {
        events = List.copyOf(events);
    }

    public boolean hasNext() {
        return nextCursor != null;
    }
}
