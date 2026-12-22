package com.hiarc.hiarc.global.properties;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 레이팅 갱신 큐 설정. 기본값은 {@code application-rating.yml} 에 있음.
 * {@code queue.*} 는 스케줄 애너테이션이 플레이스홀더로 직접 읽지만, 빠지거나 잘못된 값이 기동에서 드러나도록 여기에도 선언
 *
 * @param backfillLimit 반영 하한의 "지금 - 이 기간". 학기 시작이 더 늦으면 학기 시작이 하한
 */
@ConfigurationProperties(prefix = "hiarc.rating")
public record RatingRefreshProperties(Queue queue, Feed feed, Duration backfillLimit) {

    /** solved.ac 피드 {@code limit} 의 최대값 */
    private static final int MAX_FEED_PAGE_SIZE = 500;

    public RatingRefreshProperties {
        if (queue == null || feed == null) {
            throw new IllegalArgumentException("hiarc.rating.queue · hiarc.rating.feed 설정이 없다");
        }
        if (backfillLimit == null || backfillLimit.isNegative() || backfillLimit.isZero()) {
            throw new IllegalArgumentException("hiarc.rating.backfill-limit 은 0보다 길어야 한다: " + backfillLimit);
        }
    }

    /**
     * @param enqueueCron 적재 주기. 스프링 cron 식이고 {@code -} 면 적재하지 않음(테스트)
     * @param workerDelay 워커 틱 간격. 실제 호출 속도는 리미터의 {@code batch-per-second} 가 결정
     */
    public record Queue(String enqueueCron, Duration workerDelay) {

        public Queue {
            if (enqueueCron == null || enqueueCron.isBlank()) {
                throw new IllegalArgumentException("hiarc.rating.queue.enqueue-cron 설정이 없다");
            }
            if (workerDelay == null || workerDelay.isNegative() || workerDelay.isZero()) {
                throw new IllegalArgumentException("hiarc.rating.queue.worker-delay 는 0보다 길어야 한다: " + workerDelay);
            }
        }
    }

    /**
     * @param pageSize 피드 한 페이지의 {@code limit}. 1~500
     * @param maxPagesPerMember 회원 한 명을 한 번 갱신할 때 읽는 페이지 상한
     */
    public record Feed(int pageSize, int maxPagesPerMember) {

        public Feed {
            if (pageSize < 1 || pageSize > MAX_FEED_PAGE_SIZE) {
                throw new IllegalArgumentException(
                        "hiarc.rating.feed.page-size 는 1~" + MAX_FEED_PAGE_SIZE + " 이어야 한다: " + pageSize);
            }
            if (maxPagesPerMember < 1) {
                throw new IllegalArgumentException(
                        "hiarc.rating.feed.max-pages-per-member 는 1 이상이어야 한다: " + maxPagesPerMember);
            }
        }
    }
}
