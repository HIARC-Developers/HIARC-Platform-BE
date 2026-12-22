package com.hiarc.hiarc.domain.rating.application.refresh;

/** @param unitsUsed solved.ac 에서 응답을 받은 요청 수. 404·요청 한도·장애로 끝난 요청은 제외 */
public record RefreshResult(Outcome outcome, int feedPages, int unitsUsed) {

    public static RefreshResult of(Outcome outcome, int feedPages, int unitsUsed) {
        return new RefreshResult(outcome, feedPages, unitsUsed);
    }

    public enum Outcome {
        /** 피드를 읽어 반영. 새 풀이가 없었을 수도 있음 */
        UPDATED,
        /** 푼 문제 수가 그대로라 티어만 반영 */
        UNCHANGED,
        /** solved.ac 가 핸들을 모른다고 응답해 회원 쪽에 알림 */
        HANDLE_EXPIRED,
        /** 더는 갱신 대상이 아님(회원이 없거나, 핸들 재확인이 필요하거나, 현재 학기 승인 학회원이 아닌 경우) */
        SKIPPED,
        /** 요청 한도에 걸려 아무것도 쓰지 않음. 큐 맨 앞에 되돌릴 대상 */
        RATE_LIMITED,
        /** solved.ac 장애·응답 형식 오류·예상하지 못한 오류. 되돌리지 않고 다음 주기에 재진입 */
        FAILED,
        /** solved.ac 가 앱 자격 증명을 거부({@code 401}·{@code 403}). 남은 회원도 같은 이유로 실패하므로 워커가 큐를 비움 */
        AUTH_FAILED
    }
}
