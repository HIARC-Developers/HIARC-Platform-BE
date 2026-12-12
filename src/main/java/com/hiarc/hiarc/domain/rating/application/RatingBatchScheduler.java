package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 레이팅 06:00 일일 초기화.
 *
 * <p>LinearSolve 파트너 API 로 티어와 풀이를 읽던 15분 배치는 지웠다. solved.ac 풀이 기록을 읽는 갱신 큐({@code RatingRefreshWorker})가
 * 그 자리를 맡는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingBatchScheduler {

    private final RatingV3Repository ratingV3Repository;

    /**
     * 06:00 일일 초기화. {@code rating_v3} 의 일일 점수를 0 으로 되돌리고 스트릭을 하루 넘긴다.
     *
     * <p>외부 API 와 무관하게 {@code dailyScore} 와 {@code Streak} 4개 컬럼만 SET 하는 벌크 UPDATE 다. 갱신 큐와 겹치면 큐 쪽이 쓰기
     * 직전에 레이팅 행을 잠그고 다시 읽으므로 둘 중 하나가 끝난 뒤에 다른 쪽이 돈다({@code RatingV3Repository.findForUpdateByMemberId}).
     *
     * <p>서비스 일자 계산({@code Rating.currentServiceDate()})은 구 엔티티에 그대로 둔다. 06:00 경계 규칙은 모든 판이 같이 쓰고, 복제하면
     * 두 벌이 갈라진다.
     */
    @Scheduled(cron = "0 0 6 * * *")
    @Transactional
    public void resetDailyStatus() {
        LocalDate serviceDate = Rating.currentServiceDate();
        ratingV3Repository.resetAllDailyScoreAndStreak(serviceDate);
        log.info("rating-daily-reset serviceDate={}", serviceDate);
    }
}
