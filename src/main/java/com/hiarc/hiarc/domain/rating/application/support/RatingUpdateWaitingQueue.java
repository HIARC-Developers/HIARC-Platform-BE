package com.hiarc.hiarc.domain.rating.application.support;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.springframework.stereotype.Component;

/**
 * solved.ac 갱신 대기 인메모리 큐 (BOJ 핸들 보관).
 *
 * <p><b>인메모리 유지 결정 근거 (D4)</b>: 재시작 시 내용이 소실되고 포화 시 offer가 실패하지만, 30분 주기 스케줄러가 승인 회원 전체를 재충전하므로 유실은
 * 자가치유된다. Modulith 이벤트로 전환하면 회원 수 × 갱신 주기만큼 event_publication 행이 폭증한다(completion-mode: update가 완료 행을
 * 보존하기 때문) — 유실 허용 가능한 작업량이라 이벤트화하지 않는다. 포화 드롭은 호출부(RatingSchedulerService)가 error 로 기록한다.
 */
@Component
public class RatingUpdateWaitingQueue {

    private final BlockingQueue<String> problemUpdateQueue = new LinkedBlockingQueue<>(1200);
    private final BlockingQueue<String> tierUpdateQueue = new LinkedBlockingQueue<>(1200);

    public boolean offerToProblemQueue(String bojHandle) {
        return problemUpdateQueue.offer(bojHandle);
    }

    public String pollFromProblemQueue() {
        return problemUpdateQueue.poll();
    }

    public int sizeOfProblemQueue() {
        return problemUpdateQueue.size();
    }

    public boolean offerToTierQueue(String bojHandle) {
        return tierUpdateQueue.offer(bojHandle);
    }

    public String pollFromTierQueue() {
        return tierUpdateQueue.poll();
    }

    public int sizeOfTierQueue() {
        return tierUpdateQueue.size();
    }
}
