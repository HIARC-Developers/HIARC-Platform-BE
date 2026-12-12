package com.hiarc.hiarc.global.properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.scheduling.support.CronExpression;

/** 운영 기본값({@code application-rating.yml})이 바인딩되고 설계 값과 같은지, 잘못된 값을 기동에서 막는지 본다. */
class RatingRefreshPropertiesTest {

    private static RatingRefreshProperties bindProfileDefaults() throws IOException {
        List<PropertySource<?>> sources =
                new YamlPropertySourceLoader().load("rating", new ClassPathResource("application-rating.yml"));
        return new Binder(ConfigurationPropertySources.from(sources))
                .bind("hiarc.rating", RatingRefreshProperties.class)
                .get();
    }

    @Test
    @DisplayName("application-rating.yml 의 기본값")
    void profileDefaults() throws IOException {
        RatingRefreshProperties properties = bindProfileDefaults();

        assertThat(properties.queue().enqueueCron()).isEqualTo("0 0/15 * * * *");
        assertThat(CronExpression.isValidExpression(properties.queue().enqueueCron()))
                .isTrue();
        assertThat(properties.queue().workerDelay()).isEqualTo(Duration.ofMillis(200));
        assertThat(properties.feed().pageSize()).isEqualTo(100);
        assertThat(properties.feed().maxPagesPerMember()).isEqualTo(20);
        assertThat(properties.backfillLimit()).isEqualTo(Duration.ofDays(7));
    }

    @Test
    @DisplayName("피드 limit 은 solved.ac 최대값 500 을 넘을 수 없다")
    void rejectsTooLargePageSize() {
        assertThatThrownBy(() -> new RatingRefreshProperties.Feed(501, 20))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("반영 하한 기간은 0보다 길어야 한다")
    void rejectsZeroBackfill() {
        assertThatThrownBy(() -> new RatingRefreshProperties(
                        new RatingRefreshProperties.Queue("-", Duration.ofSeconds(1)),
                        new RatingRefreshProperties.Feed(100, 20),
                        Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
