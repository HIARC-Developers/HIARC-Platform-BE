package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.rating.dao.RatingV3Repository;
import com.hiarc.hiarc.domain.rating.domain.ServiceDate;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 레이팅 06:00 일일 초기화. 티어와 풀이는 갱신 큐({@code RatingRefreshWorker}) 담당 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingBatchScheduler {

    private final RatingV3Repository ratingV3Repository;

    /**
     * 외부 API 호출 없는 벌크 UPDATE. 갱신 큐가 쓰기 직전에 레이팅 행을 잠그므로 겹쳐도 차례로 실행
     * ({@code RatingV3Repository.findForUpdateByMemberId}). 06:00 경계 규칙은 복제하지 말고 {@link ServiceDate} 만 사용
     */
    @Scheduled(cron = "0 0 6 * * *")
    @Transactional
    public void resetDailyStatus() {
        LocalDate serviceDate = ServiceDate.current();
        ratingV3Repository.resetAllDailyScoreAndStreak(serviceDate);
        log.info("rating-daily-reset serviceDate={}", serviceDate);
    }
}
