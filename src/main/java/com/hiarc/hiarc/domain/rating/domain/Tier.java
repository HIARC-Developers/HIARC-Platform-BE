package com.hiarc.hiarc.domain.rating.domain;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Tier {
    UNRATED(0, "Unrated", 1),
    BRONZE_5(1, "Bronze 5", 1),
    BRONZE_4(2, "Bronze 4", 2),
    BRONZE_3(3, "Bronze 3", 3),
    BRONZE_2(4, "Bronze 2", 4),
    BRONZE_1(5, "Bronze 1", 5),
    SILVER_5(6, "Silver 5", 6),
    SILVER_4(7, "Silver 4", 7),
    SILVER_3(8, "Silver 3", 8),
    SILVER_2(9, "Silver 2", 9),
    SILVER_1(10, "Silver 1", 10),
    GOLD_5(11, "Gold 5", 12),
    GOLD_4(12, "Gold 4", 14),
    GOLD_3(13, "Gold 3", 16),
    GOLD_2(14, "Gold 2", 18),
    GOLD_1(15, "Gold 1", 20),
    PLATINUM_5(16, "Platinum 5", 23),
    PLATINUM_4(17, "Platinum 4", 26),
    PLATINUM_3(18, "Platinum 3", 29),
    PLATINUM_2(19, "Platinum 2", 32),
    PLATINUM_1(20, "Platinum 1", 35),
    DIAMOND_5(21, "Diamond 5", 39),
    DIAMOND_4(22, "Diamond 4", 43),
    DIAMOND_3(23, "Diamond 3", 47),
    DIAMOND_2(24, "Diamond 2", 51),
    DIAMOND_1(25, "Diamond 1", 55),
    RUBY_5(26, "Ruby 5", 60),
    RUBY_4(27, "Ruby 4", 65),
    RUBY_3(28, "Ruby 3", 70),
    RUBY_2(29, "Ruby 2", 75),
    RUBY_1(30, "Ruby 1", 80),

    /**
     * solved.ac 사용자 티어의 최상위(31).
     *
     * <p>solved.ac {@code GET /users/{handle}} 의 {@code tier} 는 31 까지 온다. 문제 {@code level} 에는 Master 가 없고(0~30)
     * 점수는 문제 레벨로만 계산하므로 {@code tierRating} 80 은 쓰이지 않는다. 값은 바로 아래인 {@link #RUBY_1} 과 같게 뒀다.
     *
     * <p>DB 에서 이 값을 받는 테이블은 {@code rating_v3} 뿐이다({@code V18} 의 {@code rating_v3_tier_check}). 구 {@code rating}
     * · {@code rating_v2} 의 tier CHECK 에는 없다. 두 테이블은 LinearSolve 티어(1~30)로만 채워진다.
     */
    MASTER(31, "Master", 80);

    private final Integer level;
    private final String tier;
    private final Integer tierRating;

    /**
     * 레벨에 해당하는 티어.
     *
     * @throws GeneralException 존재하지 않는 레벨이면 {@link ErrorStatus#TIER_LEVEL_INVALID}({@code ENUM4001}).
     *     이전에는 {@code BAD_REQUEST} 를 던졌으나, 삭제된 {@code TierCategory.fromLeveltoTierRating} 이 쓰던 전용 코드로
     *     통일했다 — 티어 레벨 오류를 일반 요청 오류와 구분할 수 있어야 한다.
     */
    public static Tier getTier(Integer level) {
        for (Tier tier : Tier.values()) {
            if (tier.getLevel().equals(level)) {
                return tier;
            }
        }
        throw new GeneralException(ErrorStatus.TIER_LEVEL_INVALID);
    }

    /**
     * 티어가 속한 디비전.
     *
     * <p>임계값의 <b>단일 출처</b>다. 이전에는 구 {@code Rating.updateTierAndDivision} 과
     * 구 {@code SeasonScore.updateDivision}(둘 다 지금은 지웠다)에 같은 3분기가 한 벌씩 있었다 — 한쪽만 고치면 두 값이 조용히 어긋난다.
     *
     * <p>경계는 {@link #PLATINUM_5} 이상이 {@code DIV_1}, {@link #GOLD_5} 이상이 {@code DIV_2}, 나머지가
     * {@code DIV_3} 이다. {@link #UNRATED} 는 최하위이므로 {@code DIV_3} 이다.
     */
    public Division toDivision() {
        if (this.level >= PLATINUM_5.level) {
            return Division.DIV_1;
        }
        if (this.level >= GOLD_5.level) {
            return Division.DIV_2;
        }
        return Division.DIV_3;
    }
}
