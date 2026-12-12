package com.hiarc.hiarc.domain.rating.application.support;

import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.dto.ProblemTierStat;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;

/**
 * LinearSolve 기간 증분 응답을 점수로 환산하는 순수 함수.
 *
 * <p><b>점수 = Σ (티어 레이팅 × 그 티어에서 푼 문제 수).</b> 기간 내 <b>최초 정답만</b> 집계된 값이 오므로(명세 §4.2) 여기서 중복 판정을 하지
 * 않는다.
 *
 * <p><b>구 {@code Solved.calculateScoreDiff} 와의 차이.</b> 구 코드는 누적 스냅샷 두 장의 차이를 구한 뒤 그 증가분을
 * {@code totalCountDiff} 로 <b>클램프</b>했다. solved.ac 가 문제 난이도를 사후 재조정하면 "푼 문제 수는 그대로인데 티어별 분포만 바뀌는" 일이
 * 생겨, 그대로 두면 점수가 유령처럼 오르내렸기 때문이다. LinearSolve 는 <b>풀이 시작 시점 난이도를 기록에 복사해 두어 값이 불변</b>이므로(명세 §5) 그
 * 방어가 필요 없다. 이식하지 않는 것이 의도다.
 *
 * <p><b>{@code totalSolved} 를 쓰지 않는 것도 의도다.</b> 합산 기준은 언제나 {@code problemStats} 다 — 티어를 모르면 점수를 낼 수
 * 없고, 두 값이 어긋나더라도 우리가 계산할 수 있는 것은 티어별 분해뿐이다.
 */
public final class SolvedStatsScorer {

    private SolvedStatsScorer() {}

    /**
     * @param stats 한 회원의 기간 내 풀이 집계. {@code null} 이거나 티어별 분해가 비어 있으면 0 이다 — "이 기간에 푼 문제가 없다" 와 같은 뜻이다.
     * @throws GeneralException {@link ErrorStatus#TIER_LEVEL_INVALID} — 응답의 {@code level} 이 문제 난이도 체계(0~30)에
     *     없다. <b>조용히 0 으로 만들지 않는다.</b> 명세가 아직 초안(v0.4)이라 체계가 어긋나면 즉시 드러나야 한다. {@link Tier#MASTER}(31)는
     *     사용자 티어에만 있고 문제 난이도에는 없으므로 여기서도 거부한다.
     * @throws GeneralException {@link ErrorStatus#LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH} — 필수 필드가 비었다.
     *     같은 이유로 0 처리하지 않는다.
     */
    public static int score(UserSolvedStats stats) {
        if (stats == null || stats.problemStats() == null) {
            return 0;
        }

        int total = 0;
        for (ProblemTierStat stat : stats.problemStats()) {
            total += scoreOf(stat);
        }
        return total;
    }

    private static int scoreOf(ProblemTierStat stat) {
        if (stat == null || stat.tier() == null || stat.tier().level() == null || stat.solved() == null) {
            throw new GeneralException(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
        }
        Tier tier = Tier.getTier(stat.tier().level());
        if (tier == Tier.MASTER) {
            throw new GeneralException(ErrorStatus.TIER_LEVEL_INVALID);
        }
        return tier.getTierRating() * stat.solved();
    }
}
