package com.hiarc.hiarc.global.modulith;

import static org.assertj.core.api.Assertions.assertThat;

import com.hiarc.hiarc.support.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Spring Modulith 이벤트 레지스트리 가동 검증.
 *
 * <p>테스트 환경(H2, ddl-auto: create-drop)에서는 JPA 레지스트리 엔티티로부터 {@code event_publication} 테이블이 생성된다. 개발
 * 서버(profile test, ddl-auto: update)도 동일하게 자동 생성되지만 운영(prod, ddl-auto: none)은 배포 전 수동 생성이 필요하다.
 */
class EventPublicationTableTest extends IntegrationTestSupport {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("event_publication 테이블이 생성된다")
    void eventPublicationTableExists() {
        Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM information_schema.tables WHERE LOWER(table_name) = 'event_publication'",
                Integer.class);

        assertThat(count).isEqualTo(1);
    }
}
