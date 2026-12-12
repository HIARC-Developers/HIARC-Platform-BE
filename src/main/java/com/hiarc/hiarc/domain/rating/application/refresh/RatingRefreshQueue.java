package com.hiarc.hiarc.domain.rating.application.refresh;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 레이팅을 갱신할 회원 번호의 대기열. 인메모리라 재시작하면 비지만 다음 적재 주기가 다시 채운다.
 *
 * <p>같은 회원은 한 번만 기다린다. 적재 스케줄러, 승인 핸들러, 워커 세 스레드가 함께 쓰므로 모든 연산을 이 객체로 동기화한다. 대기 인원이 수백 명이라
 * 경합은 문제가 되지 않는다.
 */
@Component
public class RatingRefreshQueue {

    private final Deque<Long> deque = new ArrayDeque<>();
    private final Set<Long> waiting = new HashSet<>();

    /**
     * 맨 뒤에 넣는다. 이미 기다리는 회원이면 자리를 바꾸지 않는다.
     *
     * @return 새로 넣었으면 {@code true}
     */
    public synchronized boolean enqueue(long memberV3Id) {
        if (!waiting.add(memberV3Id)) {
            return false;
        }
        deque.offerLast(memberV3Id);
        return true;
    }

    /** 맨 앞에 넣는다. 이미 기다리는 회원이면 맨 앞으로 옮긴다. */
    public synchronized void enqueueFirst(long memberV3Id) {
        if (!waiting.add(memberV3Id)) {
            deque.remove(memberV3Id);
        }
        deque.offerFirst(memberV3Id);
    }

    /** 맨 앞 회원을 꺼낸다. 비었으면 {@code null}. */
    public synchronized Long poll() {
        Long memberV3Id = deque.pollFirst();
        if (memberV3Id != null) {
            waiting.remove(memberV3Id);
        }
        return memberV3Id;
    }

    /**
     * 기다리는 회원을 모두 뺀다. 남은 회원도 같은 이유로 실패할 때 이번 주기를 멈추는 데 쓴다. 다음 적재 주기가 다시 채운다.
     *
     * @return 뺀 회원 수
     */
    public synchronized int clear() {
        int dropped = deque.size();
        deque.clear();
        waiting.clear();
        return dropped;
    }

    public synchronized int size() {
        return deque.size();
    }

    public synchronized boolean isEmpty() {
        return deque.isEmpty();
    }
}
