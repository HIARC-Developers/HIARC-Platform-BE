package com.hiarc.hiarc.domain.rating.application.refresh;

/**
 * 회원 한 명을 갱신하며 solved.ac 에서 응답을 받은 요청 수. 중간에 예외로 끝나도 그때까지 센 값을 주기 지표에 넣으려고 따로 둔다.
 *
 * <p>워커 스레드 하나가 회원 한 명 동안만 쓰므로 동기화하지 않는다.
 */
public final class CallTally {

    private int userCalls;
    private int feedPages;

    public void countUser() {
        userCalls++;
    }

    public void countFeedPage() {
        feedPages++;
    }

    public int feedPages() {
        return feedPages;
    }

    public int units() {
        return userCalls + feedPages;
    }

    public RefreshResult result(RefreshResult.Outcome outcome) {
        return RefreshResult.of(outcome, feedPages, units());
    }
}
