package com.hiarc.hiarc.domain.rating.application.refresh;

/**
 * 회원 한 명을 갱신한 결과.
 *
 * @param feedPages 읽은 활동 피드 페이지 수
 * @param unitsUsed solved.ac 에서 응답을 받은 요청 수. 404·요청 한도·장애로 끝난 요청은 세지 않는다
 */
public record RefreshResult(Outcome outcome, int feedPages, int unitsUsed) {

    public static RefreshResult of(Outcome outcome, int feedPages, int unitsUsed) {
        return new RefreshResult(outcome, feedPages, unitsUsed);
    }

    public enum Outcome {
        /** 피드를 읽어 반영했다. 새 풀이가 없었을 수도 있다. */
        UPDATED,
        /** 푼 문제 수가 그대로라 티어만 반영했다. */
        UNCHANGED,
        /** solved.ac 가 핸들을 모른다. 회원 쪽에 알렸다. */
        HANDLE_EXPIRED,
        /** 이제 갱신 대상이 아니다(현재 학기 승인 학회원이 아니거나, 회원이 없거나, 핸들을 다시 확인해야 한다). */
        SKIPPED,
        /** 요청 한도에 걸려 아무것도 쓰지 않았다. 큐 맨 앞에 되돌린다. */
        RATE_LIMITED,
        /** solved.ac 장애·응답 형식 오류·예상하지 못한 오류. 되돌리지 않고 다음 주기에 다시 들어온다. */
        FAILED,
        /**
         * solved.ac 가 앱 자격 증명을 거부했다({@code 401}·{@code 403}). 남은 회원도 같은 이유로 실패하므로 워커가 이번 주기의 큐를 비우고, 다음 적재
         * 주기에 다시 시도한다.
         */
        AUTH_FAILED
    }
}
