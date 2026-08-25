package com.hiarc.hiarc.support.fixture;

import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Tier;

/**
 * Rating 테스트 픽스처.
 *
 * <p>Rating 은 private 생성자만 노출하므로 정적 팩토리 {@link Rating#createEmptyRating()} 를 기반으로 생성한다. 티어가 필요한 경우
 * {@link Rating#updateTierAndDivision(Tier)} 로 도메인 규칙을 그대로 태워 division 을 함께 세팅한다.
 */
public final class RatingFixture {

    private RatingFixture() {}

    /** UNRATED / DIV_3 / 빈 스트릭·솔브드. */
    public static Rating empty() {
        return Rating.createEmptyRating();
    }

    /** 주어진 티어로 초기화된 Rating (division 은 도메인 규칙으로 결정). */
    public static Rating withTier(Tier tier) {
        Rating rating = Rating.createEmptyRating();
        rating.updateTierAndDivision(tier);
        return rating;
    }
}
