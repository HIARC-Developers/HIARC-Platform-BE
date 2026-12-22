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
     * 사용자 티어에만 있는 최상위(31). 문제 {@code level} 은 0~30 이고 점수는 문제 레벨로만 계산하므로 {@code tierRating} 80 은 미사용.
     * DB 의 tier CHECK 는 {@code rating_v3}(V18)만 이 값을 허용하고, 구 {@code rating}·{@code rating_v2} 는 허용하지 않음
     */
    MASTER(31, "Master", 80);

    private final Integer level;
    private final String tier;
    private final Integer tierRating;

    /** @throws GeneralException 없는 레벨이면 일반 요청 오류와 구분되는 {@link ErrorStatus#TIER_LEVEL_INVALID} */
    public static Tier getTier(Integer level) {
        for (Tier tier : Tier.values()) {
            if (tier.getLevel().equals(level)) {
                return tier;
            }
        }
        throw new GeneralException(ErrorStatus.TIER_LEVEL_INVALID);
    }

    /** 디비전 임계값의 단일 출처. 같은 분기를 다른 곳에 두면 한쪽만 고쳐져 값이 조용히 어긋나므로 복제 금지 */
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
