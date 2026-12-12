package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.rating.dao.RatingV2Repository;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 레이팅 06:00 일일 초기화.
 *
 * <p>LinearSolve 파트너 API 로 티어와 풀이를 읽던 15분 배치는 지웠다. solved.ac 풀이 기록을 읽는 갱신 큐가 그 자리를 맡는다.
 */
@Component
@RequiredArgsConstructor
public class RatingBatchScheduler {

    private final RatingV2Repository ratingV2Repository;

    /**
     * 06:00 일일 초기화. 일일 점수를 0 으로 되돌리고 스트릭을 하루 넘긴다.
     *
     * <p>외부 API 와 무관하게 {@code dailyScore} 와 {@code Streak} 4개 컬럼만 SET 하는 내부 작업이다. #196 부터 구 테이블에 쓰지 않으므로
     * 지금은 스케줄이 없다.
     *
     * <p>서비스 일자 계산({@code Rating.currentServiceDate()})은 구 엔티티에 그대로 둔다. 06:00 경계 규칙은 모든 판이 같이 쓰고,
     * 복제하면 두 벌이 갈라진다.
     */
    @Transactional
    public void resetDailyStatus() {
        ratingV2Repository.resetAllDailyScoreAndStreak(Rating.currentServiceDate());
    }
}
