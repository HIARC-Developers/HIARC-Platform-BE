package com.hiarc.hiarc.global.linearsolve.support;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.util.EnumSet;
import java.util.Set;

/**
 * LinearSolve 호출 실패를 <b>다시 시도할 가치가 있는가</b>로 가른다.
 *
 * <p>동기화 리스너는 예외를 던져 {@code event_publication} 에 미완료를 남기고 {@code EventRetryManager} 의 재시도를
 * 받는다. 그런데 재시도해도 결과가 같은 오류까지 던지면 5초 폴링이 <b>영원히</b> 같은 실패를 반복하고, 완료 모드가
 * {@code update} 라 행도 지워지지 않아 레지스트리가 부풀기만 한다. 그래서 두 부류를 나눈다.
 *
 * <ul>
 *   <li><b>재시도한다</b> — 시간이 지나면 해소될 수 있는 것: 레이트 리밋, 5xx·네트워크 오류, 토큰 만료
 *   <li><b>재시도하지 않는다</b> — 우리가 고치거나 상대가 바뀌어야 하는 것: 응답 스키마 불일치, 권한·스코프 부족,
 *       대상 없음, 요청 형태 오류
 * </ul>
 *
 * <p>{@code LINEARSOLVE_UNAUTHORIZED}(401)를 재시도 쪽에 둔 것은 의도적이다. 토큰 만료면 다음 시도에서 갱신돼 풀리고,
 * 자격증명이 아예 없으면 미완료가 쌓여 배포 누락을 드러낸다 — 조용히 포기하는 것보다 낫다(PLAN §6.2-6).
 *
 * <p>모르는 예외는 <b>재시도</b>로 본다. 재시도는 낭비로 끝나지만, 잘못 포기하면 동기화가 조용히 빠진다.
 */
public final class LinearSolveRetryPolicy {

    private static final Set<ErrorStatus> NON_RETRYABLE = EnumSet.of(
            // 명세와 응답이 어긋난다 — 상대가 고치거나 우리가 DTO 를 바꿔야 한다.
            ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH,
            // 파트너 스코프 부족 또는 팀 범위 밖 — 설정 문제라 시간이 해결하지 않는다.
            ErrorStatus.LINEARSOLVE_FORBIDDEN,
            // 대상이 없다. 삭제 요청이었다면 이미 목적이 달성된 상태다.
            ErrorStatus.LINEARSOLVE_NOT_FOUND,
            // 요청 형식이 거부됐다(422 invalid_request). 같은 요청을 다시 보내도 같은 답이 온다.
            ErrorStatus.LINEARSOLVE_INVALID_REQUEST,
            // 상대의 기존 상태와 충돌한다(409). 그쪽이 바뀌기 전에는 재시도가 무의미하다.
            ErrorStatus.LINEARSOLVE_CONFLICT,
            // 응답이 파트너 봉투가 아니다 — 라우팅·프록시 설정 문제라 시간이 해결하지 않는다.
            // 재시도 가능으로 두면 EventRetryManager 가 5초마다 영원히 같은 실패를 반복한다.
            // 복구는 재시도가 아니라 재저장(프로비저닝 재요청)이 맡는다.
            ErrorStatus.LINEARSOLVE_ENDPOINT_UNAVAILABLE,
            // 요청 형태 자체가 거부됐다 — 같은 요청을 다시 보내도 같은 답이 온다.
            ErrorStatus.LINEARSOLVE_TOO_MANY_HANDLES,
            ErrorStatus.LINEARSOLVE_INVALID_RANGE);

    private LinearSolveRetryPolicy() {}

    public static boolean isRetryable(Throwable e) {
        if (e instanceof GeneralException general && general.getCode() instanceof ErrorStatus status) {
            return !NON_RETRYABLE.contains(status);
        }
        return true;
    }
}
