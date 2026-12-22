package com.hiarc.hiarc.global.solvedac.support;

import com.hiarc.hiarc.global.properties.SolvedAcProperties;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/** 리미터 테스트용 가짜 단조 시계. 실제로 자지 않고 대기 시간만큼 시계를 앞으로 돌리며, 0에서 시작해 실행 시각과 무관 */
public final class SolvedAcTestClock implements LongSupplier {

    /** 운영 기본값과 같은 버킷 설정 */
    public static final SolvedAcProperties.RateLimit DEFAULT_RATE_LIMIT =
            new SolvedAcProperties.RateLimit(600, 2, 120, 1.6);

    private long nowNanos;
    private final List<Duration> sleeps = new ArrayList<>();

    @Override
    public long getAsLong() {
        return nowNanos;
    }

    public void advance(Duration duration) {
        nowNanos += duration.toNanos();
    }

    /** 리미터가 기다린 시간 목록 */
    public List<Duration> sleeps() {
        return List.copyOf(sleeps);
    }

    /** 이 시계로 도는 리미터. 다른 패키지의 테스트도 쓸 수 있도록 여기서 생성 */
    public SolvedAcRateLimiter newLimiter(SolvedAcProperties.RateLimit config) {
        return new SolvedAcRateLimiter(config, this, nanos -> {
            sleeps.add(Duration.ofNanos(nanos));
            nowNanos += nanos;
        });
    }
}
