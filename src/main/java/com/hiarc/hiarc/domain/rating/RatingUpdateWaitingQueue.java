package com.hiarc.hiarc.domain.rating;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import org.springframework.stereotype.Component;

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
