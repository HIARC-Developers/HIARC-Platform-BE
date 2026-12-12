package com.hiarc.hiarc.db;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import com.hiarc.hiarc.domain.member.application.MemberV3Service;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.domain.rating.application.RatingBatchScheduler;
import com.hiarc.hiarc.domain.rating.domain.Division;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.application.SemesterRolloverScheduler;
import com.hiarc.hiarc.global.modulith.EventRetryManager;
import com.hiarc.hiarc.support.IntegrationTestSupport;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.Environment;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * Flyway 마이그레이션을 <b>실제 PostgreSQL 에서 실행해</b> 검증하는 하니스.
 *
 * <p><b>왜 필요한가.</b> 기본 {@code ./gradlew build} 는 H2 {@code create-drop} + {@code spring.flyway.enabled: false}
 * 라({@code src/test/resources/application.yml}) 마이그레이션 SQL 을 <b>한 줄도 실행하지 않는다</b>. 즉 마이그레이션은 CI 에서 전혀 검증되지
 * 않는다. 이 하니스가 그 공백을 메운다.
 *
 * <p><b>왜 {@code bootRun --spring.profiles.active=prod} 가 아닌가.</b> 로컬에서 {@code prod} 기동은 불가능하다 —
 * {@code application-datasource.yml} 의 {@code spring.data.redis.host: redis} 가 환경변수가 아닌 하드코딩이고,
 * {@code application-linearsolve.yml} 의 파트너 provider {@code issuer-uri} 가 기동 시점에 discovery 를 부른다. 대신 test 리소스의
 * {@code application.yml}(프로필 {@code local}, 도달 불가 더미 endpoint)을 재사용하고 <b>datasource 만 실제 PostgreSQL 로
 * 갈아끼운다</b>.
 *
 * <p><b>실행 방법.</b> {@code migration} 태그가 붙어 있어 {@code test} 태스크에서 제외된다 — 로컬 검증 DB 가 없는 CI 에서 깨지면 안 되기
 * 때문이다. 전용 태스크로 돌린다:
 *
 * <pre>{@code
 * docs/local-db/reset.sh     # 기준 상태로 되돌린 뒤 (필수 — 아래 주의 참고)
 * ./gradlew migrationTest
 * }</pre>
 *
 * <p><b>주의 — {@code reset.sh} 없이 반복하면 안 된다.</b> 이전 회차가 적용한 마이그레이션이 남아 있으면 Flyway 가 "이미 적용됨" 으로
 * <b>조용히 통과</b>시킨다. 마이그레이션을 고쳐도 초록불이 뜨는, 가장 속기 쉬운 실패 모드다.
 *
 * <p><b>두 시나리오.</b>
 *
 * <ul>
 *   <li>{@link BaselinedDatabase} — dev·prod 와 같은 상태(= {@code V1 BASELINE} 행이 이미 있는 DB). 운영에서 실제로 일어나는
 *       일을 재현한다.
 *   <li>{@link EmptyDatabase} — 빈 DB 에 V1 부터 전량 적용. 스크래치 검증·재해복구 경로다.
 * </ul>
 */
@Tag("migration")
class FlywayMigrationVerificationTest {

    /** 로컬 검증 DB. {@code docs/local-db/README.md} 참고. 읽기 전용 운영 스냅샷(5433)이 아니다. */
    private static final String HOST_PORT = "localhost:15432";

    private static final String ADMIN_URL = "jdbc:postgresql://" + HOST_PORT + "/postgres";
    private static final String USERNAME = "postgres";
    private static final String PASSWORD = "postgres";

    /** 시나리오 B 전용 DB. 매 실행마다 drop/create 되므로 안에 무엇이 있든 상관없다. */
    private static final String EMPTY_DB_NAME = "hiarc_migration_test";

    private static final String EMPTY_DB_URL = "jdbc:postgresql://" + HOST_PORT + "/" + EMPTY_DB_NAME;

    /**
     * 두 시나리오 공통 설정.
     *
     * <p>{@code spring.flyway.*} 를 여기서 <b>명시적으로</b> 선언하는 이유: 운영 Flyway 설정은
     * {@code application-datasource.yml} 에 있는데 그 파일은 {@code datasource} 프로필에 걸려 있고, 그 프로필은
     * {@code POSTGRESQL_*} 환경변수를 요구해 테스트에서 활성화할 수 없다. 그래서 값을 복제한다 — 복제본이 원본과 어긋나면 이 하니스의 판정이
     * 무의미해지므로 {@link BaselinedDatabase#productionFlywaySettingsAreMirrored()} 가 매 실행마다 대조한다.
     */
    @TestPropertySource(
            properties = {
                "spring.datasource.driver-class-name=org.postgresql.Driver",
                "spring.datasource.username=" + USERNAME,
                "spring.datasource.password=" + PASSWORD,
                // --- 운영(application-datasource.yml) 복제 — 아래 drift 가드가 대조한다 ---
                "spring.flyway.enabled=true",
                "spring.flyway.locations=classpath:db/migration",
                "spring.flyway.baseline-on-migrate=true",
                "spring.flyway.baseline-version=1",
                "spring.flyway.baseline-description=pre-flyway schema (hibernate ddl-auto 시절)",
                "spring.flyway.validate-on-migrate=true",
                "spring.flyway.out-of-order=false",
                // 마이그레이션이 끝난 스키마를 엔티티 매핑이 그대로 받아들이는지까지 확인한다.
                // 운영 기동 순서(FlywayMigrationInitializer → EntityManagerFactory)와 동일하다.
                "spring.jpa.hibernate.ddl-auto=validate",
            })
    abstract static class MigrationTestBase extends IntegrationTestSupport {

        @Autowired
        protected JdbcTemplate jdbcTemplate;

        @Autowired
        protected Environment environment;

        /**
         * 스케줄러 무력화.
         *
         * <p>{@code SchedulingConfig} 의 {@code @EnableScheduling} 은 프로필과 무관하게 켜져 있고, {@code EventRetryManager}
         * 는 {@code fixedDelay} 라 컨텍스트가 뜨자마자 돈다. 이 하니스는 H2 가 아니라 <b>실데이터가 든 dev 사본</b>에 붙으므로 그대로 두면
         * 검증 도중 실제 쓰기가 섞일 수 있다. 목으로 갈아끼워 아무 일도 하지 않게 만든다.
         *
         * <p>{@code RatingBatchScheduler} 의 06:00 초기화도 실데이터에 쓰므로 막아 둔다. 레이팅 갱신 큐의 적재 스케줄러와 워커는 테스트
         * 설정({@code hiarc.rating.queue})이 적재를 끄고 워커 첫 틱을 1시간 뒤로 미뤄 두므로 따로 막지 않는다.
         */
        @MockitoBean
        private RatingBatchScheduler ratingBatchScheduler;

        @MockitoBean
        private SemesterRolloverScheduler semesterRolloverScheduler;

        @MockitoBean
        private EventRetryManager eventRetryManager;

        /** {@code flyway_schema_history} 전체를 적용 순서대로. */
        protected List<Map<String, Object>> migrationHistory() {
            return jdbcTemplate.queryForList("SELECT installed_rank, version, description, type, success"
                    + " FROM flyway_schema_history ORDER BY installed_rank");
        }

        protected boolean tableExists(String table) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM information_schema.tables"
                            + " WHERE table_schema = 'public' AND table_name = ?",
                    Integer.class,
                    table);
            return count != null && count == 1;
        }

        protected boolean indexExists(String indexName) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM pg_indexes WHERE schemaname = 'public' AND indexname = ?",
                    Integer.class,
                    indexName);
            return count != null && count == 1;
        }

        protected boolean columnExists(String table, String column) {
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM information_schema.columns"
                            + " WHERE table_schema = 'public' AND table_name = ? AND column_name = ?",
                    Integer.class,
                    table,
                    column);
            return count != null && count == 1;
        }

        /** {@code pg_indexes.indexdef} — 표현식·부분 인덱스의 정의까지 본다. */
        protected String indexDefinition(String indexName) {
            return jdbcTemplate.queryForObject(
                    "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND indexname = ?",
                    String.class,
                    indexName);
        }

        /** {@code pg_get_constraintdef} — CHECK 제약이 허용하는 값 목록을 본다. */
        protected String constraintDefinition(String table, String constraintName) {
            return jdbcTemplate.queryForObject(
                    "SELECT pg_get_constraintdef(c.oid) FROM pg_constraint c"
                            + " WHERE c.conrelid = ?::regclass AND c.conname = ?",
                    String.class,
                    table,
                    constraintName);
        }

        // ── V16~V20 (#194) — 두 시나리오 공통 ─────────────────────────────────────────────
        //
        // V3 테이블 여섯 개 모두 엔티티가 있어 컨텍스트 기동(ddl-auto: validate)이 매핑을 검증한다.
        // 여기서는 마이그레이션이 무엇을 만들었는지(빈 테이블, 제약)를 직접 본다.

        private static final List<String> V3_TABLES = List.of(
                "member_v3",
                "semester_member_v3",
                "rating_v3",
                "season_score_v3",
                "event_score_v3",
                "solved_problem_v3");

        @Test
        @DisplayName("V16~V20 이 적용되고 V3 테이블 여섯 개가 비어 있는 채로 생긴다")
        void v3TablesAreCreatedEmpty() {
            List<String> versions = migrationHistory().stream()
                    .map(row -> (String) row.get("version"))
                    .toList();
            assertThat(versions).contains("16", "17", "18", "19", "20");

            for (String table : V3_TABLES) {
                assertThat(tableExists(table)).as("%s 가 없다", table).isTrue();
                assertThat(jdbcTemplate.queryForObject("SELECT count(*) FROM " + table, Integer.class))
                        .as("%s 는 빈 테이블로 시작한다 — 이 이슈는 데이터를 옮기지 않는다", table)
                        .isZero();
            }
        }

        /**
         * 회원 번호 시작값. H2 테스트에는 적용되지 않아 여기서만 확인할 수 있다.
         *
         * <p>시퀀스 정의(시작값·증가분)를 본다. 아직 번호를 꺼내지 않았다는 사실은 dev 사본에서
         * ({@link BaselinedDatabase#memberV3NumberingIsUnused()}), 실제로 한 행을 넣어 보는 검사는 매번 새로 만드는 빈 DB 에서
         * ({@link EmptyDatabase#firstMemberV3NumberIsOneMillion()}) 따로 한다. 빈 DB 쪽 검사는 시퀀스를 한 칸 소모하고, 그 소모는
         * 롤백되지 않으므로 "아직 안 쓰였다" 는 단언은 여기 공통 검사에 둘 수 없다.
         */
        @Test
        @DisplayName("member_v3 번호 시퀀스는 1,000,000 에서 시작해 1씩 증가한다")
        void memberV3NumberingStartsAtOneMillion() {
            Map<String, Object> sequence = memberV3Sequence();

            assertThat(((Number) sequence.get("seqstart")).longValue())
                    .as("구 member_id 와 겹치지 않도록 1,000,000 부터 시작해야 한다")
                    .isEqualTo(1_000_000L);
            assertThat(((Number) sequence.get("seqincrement")).longValue()).isEqualTo(1L);
        }

        /** member_v3 의 identity 시퀀스 정의와 현재 값. {@code last_value} 는 아직 한 번도 꺼내지 않았으면 NULL 이다. */
        protected Map<String, Object> memberV3Sequence() {
            return jdbcTemplate.queryForMap("""
                    SELECT s.seqstart, s.seqincrement, ps.last_value
                    FROM pg_sequence s
                    JOIN pg_class c ON c.oid = s.seqrelid
                    JOIN pg_sequences ps ON ps.schemaname = 'public' AND ps.sequencename = c.relname
                    WHERE s.seqrelid = pg_get_serial_sequence('member_v3', 'member_v3_id')::regclass
                    """);
        }

        /**
         * {@code rating_v3.tier} CHECK 와 {@link Tier} enum 이 같은 값 집합인지 대조한다.
         *
         * <p>enum 에 값을 더하고 CHECK 를 넓히지 않으면 H2 테스트는 통과하고(Hibernate 가 enum 으로 제약을 만든다) 운영 DB 에서만 INSERT 가
         * 실패한다. 대조는 이 하니스만 할 수 있다.
         */
        @Test
        @DisplayName("rating_v3 의 tier·division CHECK 가 Tier·Division enum 과 정확히 같다 (MASTER 포함)")
        void ratingV3ChecksMatchEnums() {
            assertThat(allowedValues(constraintDefinition("rating_v3", "rating_v3_tier_check")))
                    .containsExactlyInAnyOrderElementsOf(
                            Arrays.stream(Tier.values()).map(Enum::name).toList())
                    .contains("MASTER");
            assertThat(allowedValues(constraintDefinition("rating_v3", "rating_v3_division_check")))
                    .containsExactlyInAnyOrderElementsOf(
                            Arrays.stream(Division.values()).map(Enum::name).toList());
        }

        @Test
        @DisplayName("V3 테이블의 유니크 인덱스가 설계대로 생긴다")
        void v3UniqueIndexesExist() {
            assertThat(indexDefinition("ux_member_v3_solvedac_user_id")).contains("UNIQUE", "(solvedac_user_id)");
            assertThat(indexDefinition("ux_member_v3_handle"))
                    .as("핸들은 대소문자를 무시해 유일하다 — V7 과 같은 lower() 표현식 인덱스")
                    .contains("UNIQUE", "lower((handle)::text)");
            assertThat(indexDefinition("ux_semester_member_v3_semester_member"))
                    .contains("UNIQUE", "(semester_id, member_v3_id)");
            assertThat(indexDefinition("ux_rating_v3_member")).contains("UNIQUE", "(member_v3_id)");
            assertThat(indexDefinition("ux_season_score_v3_season_member"))
                    .contains("UNIQUE", "(season_id, semester_member_v3_id)");
            assertThat(indexDefinition("ux_event_score_v3_event_member"))
                    .contains("UNIQUE", "(event_id, semester_member_v3_id)");
            assertThat(indexDefinition("ux_solved_problem_v3_member_problem"))
                    .contains("UNIQUE", "(member_v3_id, problem_id, sub_id)");
            assertThat(indexDefinition("ix_solved_problem_v3_member_solved_at"))
                    .doesNotContain("UNIQUE")
                    .contains("(member_v3_id, solved_at)");
        }

        /**
         * V20 — 사람을 가리키는 기존 테이블의 V3 참조 컬럼.
         *
         * <p>컬럼마다 member_v3 로 가는 FK 가 <b>정확히 하나</b> 있어야 한다. 0 이면 DO 블록이 돌지 않은 것이고, 2 이상이면 멱등 가드가 깨진
         * 것이다(V2 가 막으려던 "해시 이름 FK 옆에 하나 더" 와 같은 실패).
         */
        @Test
        @DisplayName("V20 이 콘텐츠·감사 컬럼 9개에 member_v3 FK 를 하나씩 붙이고 기존 행은 비워 둔다")
        void memberV3RefsAreAdded() {
            List<List<String>> refs = List.of(
                    List.of("study", "instructor_v3_id"),
                    List.of("student", "member_v3_id"),
                    List.of("award", "member_v3_id"),
                    List.of("award", "created_member_v3_id"),
                    List.of("award", "modified_member_v3_id"),
                    List.of("announcement", "created_member_v3_id"),
                    List.of("announcement", "modified_member_v3_id"),
                    List.of("semester", "created_member_v3_id"),
                    List.of("semester", "modified_member_v3_id"));

            for (List<String> ref : refs) {
                String table = ref.get(0);
                String column = ref.get(1);
                assertThat(columnExists(table, column))
                        .as("%s.%s 가 없다", table, column)
                        .isTrue();

                Integer foreignKeys = jdbcTemplate.queryForObject("""
                        SELECT count(*)
                        FROM pg_constraint c
                        JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
                        WHERE c.conrelid = ?::regclass
                          AND c.contype = 'f'
                          AND cardinality(c.conkey) = 1
                          AND a.attname = ?
                          AND c.confrelid = 'member_v3'::regclass
                        """, Integer.class, table, column);
                assertThat(foreignKeys)
                        .as("%s.%s → member_v3 FK 개수", table, column)
                        .isEqualTo(1);

                Integer filled = jdbcTemplate.queryForObject(
                        "SELECT count(*) FROM " + table + " WHERE " + column + " IS NOT NULL", Integer.class);
                assertThat(filled)
                        .as("%s.%s 는 기존 행에서 비어 있어야 한다 — 이 이슈는 백필하지 않는다", table, column)
                        .isZero();
            }

            assertThat(indexDefinition("ux_student_study_member_v3"))
                    .as("전환 전 수강생 행(member_v3_id NULL)은 인덱스에 들어오지 않는 부분 유니크 인덱스")
                    .contains("UNIQUE", "(study_id, member_v3_id)", "WHERE (member_v3_id IS NOT NULL)");
        }

        /** {@code CHECK ((x)::text = ANY ((ARRAY['A'::character varying, ...])::text[]))} 에서 따옴표 안의 값만 뽑는다. */
        private static List<String> allowedValues(String checkDefinition) {
            return Pattern.compile("'([^']*)'")
                    .matcher(checkDefinition)
                    .results()
                    .map(match -> match.group(1))
                    .toList();
        }
    }

    /**
     * 시나리오 A — 이미 baseline 처리된 DB (dev·prod 와 동일한 상태).
     *
     * <p>{@code flyway_schema_history} 에 {@code version=1, type=BASELINE} 행이 이미 있다. 운영에서 실제로 일어나는 일이 여기서
     * 그대로 재현된다.
     */
    @Nested
    @Tag("migration")
    @TestPropertySource(properties = "spring.datasource.url=" + ADMIN_URL)
    @DisplayName("시나리오 A — baselined DB (dev·prod 재현)")
    class BaselinedDatabase extends MigrationTestBase {

        @Test
        @DisplayName("컨텍스트가 뜬다 = Flyway migrate + validate 통과 + Hibernate ddl-auto:validate 통과")
        void contextLoads() {
            // 이 테스트의 본체는 컨텍스트 로드 그 자체다.
            // Flyway 가 실패하면 FlywayMigrationInitializer 에서, 엔티티 매핑이 어긋나면
            // EntityManagerFactory 생성에서 컨텍스트가 죽어 여기까지 오지 못한다.
            assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
        }

        @Test
        @DisplayName("V1 은 BASELINE 행으로 남아 있고 이후 버전이 모두 성공 상태다")
        void baselineRowIsPreserved() {
            List<Map<String, Object>> history = migrationHistory();

            assertThat(history).isNotEmpty();
            assertThat(history).allSatisfy(row -> assertThat(row.get("success"))
                    .as("실패한 마이그레이션이 남아 있으면 다음 기동이 통째로 막힌다: %s", row)
                    .isEqualTo(true));

            Map<String, Object> first = history.getFirst();
            assertThat(first.get("version")).isEqualTo("1");
            assertThat(first.get("type"))
                    .as("dev·prod 는 baseline-on-migrate 로 V1 을 건너뛴 상태다. "
                            + "여기가 SQL 이면 로컬 DB 가 기준 상태가 아니다 — docs/local-db/reset.sh 를 먼저 돌려라")
                    .isEqualTo("BASELINE");
        }

        @Test
        @DisplayName("V2~V5 가 SQL 로 적용돼 있다")
        void versionedMigrationsAreApplied() {
            List<String> versions = migrationHistory().stream()
                    .filter(row -> "SQL".equals(row.get("type")))
                    .map(row -> (String) row.get("version"))
                    .toList();

            assertThat(versions).contains("2", "3", "4", "5");
        }

        @Test
        @DisplayName("핵심 테이블이 존재한다")
        void coreTablesExist() {
            assertThat(tableExists("member")).isTrue();
            assertThat(tableExists("semester")).isTrue();
            assertThat(tableExists("event_publication")).isTrue();
        }

        /**
         * dev·prod 에 V16 이 막 적용된 상태에서는 member_v3 번호를 아직 하나도 꺼내지 않았다. 그래서 #196 이 첫 회원을 넣으면 1,000,000 을
         * 받는다. 이 하니스는 dev 사본에 쓰지 않으므로 행을 넣어 확인하지 않고 시퀀스 상태만 본다.
         */
        @Test
        @DisplayName("dev 사본의 member_v3 번호는 아직 하나도 쓰이지 않았다")
        void memberV3NumberingIsUnused() {
            assertThat(memberV3Sequence().get("last_value"))
                    .as("이미 번호를 꺼냈다면 첫 회원이 1,000,000 을 받지 못한다 — docs/local-db/reset.sh 를 먼저 돌려라")
                    .isNull();
        }

        /**
         * V10 백필 검증. <b>실데이터가 든 dev 사본에서만 의미가 있다</b> — 빈 DB(시나리오 B)에서는 양쪽 다 0 이라 자명하게 통과한다.
         *
         * <p>행 수를 상수(343)로 박지 않는 이유: 사본을 다시 뜨면 회원 수가 달라진다. 고정하려는 성질은 "343 건" 이 아니라 <b>"빠짐없이 만들어졌다"</b>
         * 이므로 member 테이블과 대조한다.
         */
        @Test
        @DisplayName("V10 백필이 모든 회원에게 rating_v2 를 만든다")
        void backfillCoversEveryMember() {
            Integer members = jdbcTemplate.queryForObject("SELECT count(*) FROM member", Integer.class);
            Integer ratings = jdbcTemplate.queryForObject("SELECT count(*) FROM rating_v2", Integer.class);

            assertThat(members).isPositive();
            assertThat(ratings)
                    .as("rating_v2 가 없는 회원이 있으면 첫 배치에서 그 회원만 조용히 누락된다")
                    .isEqualTo(members);

            Integer uncounted = jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM member m
                    WHERE NOT EXISTS (SELECT 1 FROM rating_v2 r WHERE r.member_id = m.member_id)
                    """, Integer.class);
            assertThat(uncounted).isZero();

            // 백필된 행은 "아직 한 번도 집계하지 않은" 상태여야 한다 — 커서 NULL 이 첫 배치의 학기 시작 집계를 유발한다.
            Integer withCursor = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM rating_v2 WHERE stats_cursor_at IS NOT NULL", Integer.class);
            assertThat(withCursor).isZero();
        }

        /**
         * V14 검증. <b>실데이터가 든 dev 사본에서만 의미가 있다</b> — 빈 DB(시나리오 B)에서는 대상이 0건이라 자명하게 통과한다.
         *
         * <p>고정하려는 성질은 세 가지다. ① 레거시 Google 행에 빠짐없이 접두사가 붙었다 ② 이중 부착이 없다 ③ <b>백업에서 원값을 되찾을 수
         * 있다</b>. ③ 이 가장 중요하다 — Flyway 는 undo 를 하지 않으므로 이 테이블이 유일한 복구 경로다.
         */
        @Test
        @DisplayName("V14 가 레거시 Google 값에 접두사를 붙이고 원값을 백업한다")
        void legacyGoogleValuesArePrefixedAndBackedUp() {
            Integer legacy = jdbcTemplate.queryForObject(
                    "SELECT count(*) FROM member WHERE oauth_provider = 'GOOGLE'", Integer.class);
            assertThat(legacy).as("이관이 끝나 GOOGLE 잔여가 0건이면 이 검증은 의미를 잃는다").isPositive();

            // ① 접두사 누락 0건. NULL 은 대상이 아니다.
            Integer unprefixed = jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM member
                    WHERE oauth_provider = 'GOOGLE'
                      AND (linear_solve_handle IS NOT NULL AND linear_solve_handle NOT LIKE '[GOOGLE]%'
                        OR email               IS NOT NULL AND email               NOT LIKE '[GOOGLE]%'
                        OR phone_address       IS NOT NULL AND phone_address       NOT LIKE '[GOOGLE]%'
                        OR student_id          IS NOT NULL AND student_id          NOT LIKE '[GOOGLE]%')
                    """, Integer.class);
            assertThat(unprefixed).as("접두사가 빠진 행이 남으면 그 값으로 중복 가입이 그대로 막힌다").isZero();

            // ② 이중 부착 0건 — 멱등 가드가 실제로 동작했는지.
            Integer doublePrefixed = jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM member
                    WHERE linear_solve_handle LIKE '[GOOGLE][GOOGLE]%'
                       OR email               LIKE '[GOOGLE][GOOGLE]%'
                       OR phone_address       LIKE '[GOOGLE][GOOGLE]%'
                       OR student_id          LIKE '[GOOGLE][GOOGLE]%'
                    """, Integer.class);
            assertThat(doublePrefixed).isZero();

            // LINEARSOLVE 행은 오염되지 않아야 한다 — WHERE 절이 실제로 걸러내는지.
            Integer collateral = jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM member
                    WHERE oauth_provider <> 'GOOGLE'
                      AND (linear_solve_handle LIKE '[GOOGLE]%' OR email LIKE '[GOOGLE]%'
                        OR phone_address LIKE '[GOOGLE]%' OR student_id LIKE '[GOOGLE]%')
                    """, Integer.class);
            assertThat(collateral).isZero();

            // ③ 백업이 전원을 담았고, 접두사를 떼면 원값과 정확히 일치한다.
            Integer backedUp =
                    jdbcTemplate.queryForObject("SELECT count(*) FROM member_legacy_google_backup", Integer.class);
            assertThat(backedUp).isEqualTo(legacy);

            Integer notRestorable = jdbcTemplate.queryForObject("""
                    SELECT count(*)
                    FROM member m JOIN member_legacy_google_backup b USING (member_id)
                    WHERE substr(m.linear_solve_handle, 9) IS DISTINCT FROM b.linear_solve_handle
                       OR substr(m.email, 9)               IS DISTINCT FROM b.email
                       OR substr(m.phone_address, 9)       IS DISTINCT FROM b.phone_address
                       OR substr(m.student_id, 9)          IS DISTINCT FROM b.student_id
                    """, Integer.class);
            assertThat(notRestorable)
                    .as("백업에서 원값을 되찾지 못하면 되돌릴 방법이 없다 — Flyway 는 undo 하지 않는다")
                    .isZero();
        }

        /**
         * V15 검증. 지운 LinearSolve 리스너 앞으로 미완료 발행이 남지 않아야 한다.
         *
         * <p>기준 사본에 해당 행이 없으면 자명하게 통과한다. 고정하려는 성질은 "적용 뒤 0건" 이다.
         */
        /**
         * V21 검증. 학기 회원 이벤트 세 종류의 미완료 발행이 남지 않아야 한다.
         *
         * <p>남아 있으면 #196 이후 핸들러가 구 번호(또는 이름이 바뀐 필드라 null)로 재시도한다. 기준 사본에 해당 행이 없으면 자명하게 통과한다.
         */
        @Test
        @DisplayName("V21 뒤에는 학기 회원 이벤트의 미완료 발행이 남지 않는다")
        void semesterMemberPublicationsAreCompleted() {
            Integer incomplete = jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM event_publication
                    WHERE completion_date IS NULL
                      AND (event_type LIKE '%.SemesterMemberStatusChangedEvent'
                        OR event_type LIKE '%.SemesterMemberAdminRoleChangedEvent'
                        OR event_type LIKE '%.SemesterMemberApprovedEvent')
                    """, Integer.class);
            assertThat(incomplete).isZero();
        }

        /**
         * V21 의 UPDATE 를 직접 넣은 행에 다시 돌려 본다. 기준 사본에 미완료 행이 없어도 패턴이 세 이벤트만 닫는지 확인한다.
         *
         * <p>V21 은 {@code completion_date IS NULL} 가드라 다시 실행해도 이미 닫은 행은 건드리지 않는다. 넣은 행은 끝나면 지운다.
         */
        @Test
        @DisplayName("V21 은 학기 회원 이벤트 세 종류의 미완료 발행만 닫는다")
        void v21ClosesOnlySemesterMemberPublications() throws Exception {
            String v21 = new ClassPathResource("db/migration/V21__complete_semester_member_publications.sql")
                    .getContentAsString(StandardCharsets.UTF_8);
            String pkg = "com.hiarc.hiarc.domain.semester.domain.event.";
            Map<UUID, String> targets = Map.of(
                    UUID.randomUUID(), pkg + "SemesterMemberStatusChangedEvent",
                    UUID.randomUUID(), pkg + "SemesterMemberAdminRoleChangedEvent",
                    UUID.randomUUID(), pkg + "SemesterMemberApprovedEvent");
            UUID other = UUID.randomUUID();
            String insert =
                    "INSERT INTO event_publication (id, publication_date, event_type, listener_id, serialized_event,"
                            + " status, completion_attempts) VALUES (?, now(), ?, 'v21-test-listener', '{}', 'PUBLISHED', 0)";
            try {
                targets.forEach((id, type) -> jdbcTemplate.update(insert, id, type));
                jdbcTemplate.update(insert, other, pkg + "SemesterStartedEvent");

                jdbcTemplate.execute(v21);

                for (UUID id : targets.keySet()) {
                    Map<String, Object> row = jdbcTemplate.queryForMap(
                            "SELECT completion_date, status FROM event_publication WHERE id = ?", id);
                    assertThat(row.get("completion_date")).as(targets.get(id)).isNotNull();
                    assertThat(row.get("status")).as(targets.get(id)).isEqualTo("COMPLETED");
                }
                assertThat(jdbcTemplate.queryForObject(
                                "SELECT completion_date FROM event_publication WHERE id = ?", Object.class, other))
                        .as("다른 이벤트의 미완료 발행은 그대로 둔다")
                        .isNull();
            } finally {
                jdbcTemplate.update("DELETE FROM event_publication WHERE listener_id = 'v21-test-listener'");
            }
        }

        @Test
        @DisplayName("V15 뒤에는 지운 LinearSolve 리스너 앞으로 미완료 발행이 남지 않는다")
        void removedListenerPublicationsAreCompleted() {
            Integer incomplete = jdbcTemplate.queryForObject("""
                    SELECT count(*) FROM event_publication
                    WHERE completion_date IS NULL
                      AND (listener_id LIKE '%LinearSolveTeamEventListener%'
                        OR listener_id LIKE '%StudyProvisionEventListener%'
                        OR listener_id LIKE '%AnnouncementSyncEventListener%')
                    """, Integer.class);
            assertThat(incomplete)
                    .as("받을 리스너가 없는 발행이 남으면 EventRetryManager 가 매시간 데드 레터로 경고한다")
                    .isZero();
        }

        /**
         * drift 가드 — 이 하니스가 복제한 {@code spring.flyway.*} 가 운영 설정과 같은지 대조한다.
         *
         * <p>이 검증이 없으면 {@code application-datasource.yml} 이 바뀌었을 때 하니스만 옛 값으로 남아, "로컬에서 통과했는데 배포에서
         * 실패" 하는 최악의 실패 모드가 생긴다.
         */
        @Test
        @DisplayName("복제한 Flyway 설정이 application-datasource.yml 과 일치한다")
        void productionFlywaySettingsAreMirrored() throws Exception {
            List<PropertySource<?>> loaded = new YamlPropertySourceLoader()
                    .load("application-datasource", new ClassPathResource("application-datasource.yml"));
            assertThat(loaded).as("application-datasource.yml 을 읽지 못했다").isNotEmpty();
            PropertySource<?> production = loaded.getFirst();

            // enabled 는 의도적으로 제외한다 — 운영은 true, test 리소스 기본값은 false 이고
            // 이 하니스가 true 로 되돌린다. 나머지는 전부 같아야 한다.
            List<String> guarded = List.of(
                    "spring.flyway.locations",
                    "spring.flyway.baseline-on-migrate",
                    "spring.flyway.baseline-version",
                    "spring.flyway.baseline-description",
                    "spring.flyway.validate-on-migrate",
                    "spring.flyway.out-of-order");

            for (String key : guarded) {
                Object expected = production.getProperty(key);
                assertThat(expected)
                        .as("%s 가 application-datasource.yml 에서 사라졌다 — 하니스도 함께 고쳐야 한다", key)
                        .isNotNull();
                assertThat(environment.getProperty(key))
                        .as("%s 가 운영 설정과 다르다. 하니스의 @TestPropertySource 를 맞춰라", key)
                        .isEqualTo(String.valueOf(expected));
            }
        }
    }

    /**
     * 시나리오 B — 빈 DB 에 V1 부터 전량 적용.
     *
     * <p>재해복구·신규 환경·스크래치 검증이 밟는 경로다. 시나리오 A 가 "이미 현재 상태인 DB" 만 검증하는 것과 달리, 여기서는 체인 전체가
     * <b>아무것도 없는 상태에서</b> 성립하는지를 본다 — 과거 {@code ddl-auto: update} 가 만들어 둔 객체에 우연히 기대는 마이그레이션은
     * 시나리오 A 를 통과해도 여기서 걸린다.
     *
     * <p>{@code V1__baseline_schema.sql} 은 <b>Flyway 도입 직전(2026-08-05) 운영 스키마</b>다. 따라서 여기서는 V2~V8 이
     * 전부 <b>실제로 실행된다</b> — V2 가 감사 컬럼을 붙이고, V3 가 {@code event_publication} 을 만들고, V4 가 OIDC 컬럼과
     * 유니크 인덱스를 얹고, V6 가 {@code boj_handle} 을 개명하고, V7 이 함수 인덱스를 만들고, V8 이 {@code rating_v2} 를
     * 만든다.
     *
     * <p>그래서 이 시나리오가 통과한다는 것은 <b>"운영 스냅샷 + 전체 마이그레이션 = 현재 엔티티 매핑"</b> 이 성립한다는 뜻이다
     * (Hibernate {@code ddl-auto: validate} 가 마지막에 검증한다).
     */
    @Nested
    @Tag("migration")
    @TestPropertySource(
            properties = {
                "spring.datasource.url=" + EMPTY_DB_URL,
                // 운영에서 Flyway 전용 URL 을 쓰는 경우(세션 풀러 분리)를 그대로 재현해 둔다.
                "spring.flyway.url=" + EMPTY_DB_URL,
                "spring.flyway.user=" + USERNAME,
                "spring.flyway.password=" + PASSWORD,
            })
    @DisplayName("시나리오 B — 빈 DB (스크래치 검증·재해복구)")
    // 첫 회원 번호 검증이 member_v3 시퀀스를 쓰는 다른 테스트보다 먼저 돌아야 한다. 시퀀스는 롤백되지 않는다.
    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
    class EmptyDatabase extends MigrationTestBase {

        /**
         * 컨텍스트가 뜨기 전에 DB 를 새로 만든다.
         *
         * <p>{@code @DynamicPropertySource} 는 컨텍스트 refresh <b>이전</b>에 호출되는 것이 보장된 유일한 훅이다. {@code @BeforeAll}
         * 은 테스트 인스턴스 생성(=컨텍스트 로드) 과의 순서가 JUnit·Spring 확장 콜백 순서에 의존해 취약하다.
         *
         * <p>등록하는 프로퍼티는 위 {@code @TestPropertySource} 와 같은 값이다 — 이 메서드의 목적은 프로퍼티가 아니라 <b>부수효과(DB
         * 재생성)</b> 이고, 등록은 훅이 실제로 돌았음을 드러내기 위한 것이다.
         */
        @DynamicPropertySource
        static void recreateEmptyDatabase(DynamicPropertyRegistry registry) throws SQLException {
            try (Connection connection = DriverManager.getConnection(ADMIN_URL, USERNAME, PASSWORD);
                    Statement statement = connection.createStatement()) {
                // WITH (FORCE) 는 PG13+. 남아 있는 커넥션 때문에 drop 이 매달리는 것을 막는다.
                statement.execute("DROP DATABASE IF EXISTS " + EMPTY_DB_NAME + " WITH (FORCE)");
                statement.execute("CREATE DATABASE " + EMPTY_DB_NAME);
            }
            registry.add("spring.datasource.url", () -> EMPTY_DB_URL);
        }

        @Test
        @DisplayName("컨텍스트가 뜬다 = 빈 DB 에서 V1→V21 체인이 전부 적용된다")
        void contextLoads() {
            assertThat(jdbcTemplate.queryForObject("SELECT 1", Integer.class)).isEqualTo(1);
        }

        @Test
        @DisplayName("V1 이 BASELINE 이 아니라 SQL 로 실제 적용되고, 이후 버전이 빠짐없이 이어진다")
        void baselineIsActuallyExecuted() {
            List<Map<String, Object>> history = migrationHistory();

            assertThat(history).allSatisfy(row -> assertThat(row.get("success")).isEqualTo(true));
            assertThat(history)
                    .as("빈 DB 에서는 baseline 이 발동하지 않아야 한다 — 발동했다면 DB 가 비어 있지 않았다는 뜻이다")
                    .noneSatisfy(row -> assertThat(row.get("type")).isEqualTo("BASELINE"));

            List<String> versions =
                    history.stream().map(row -> (String) row.get("version")).toList();
            assertThat(versions)
                    .as("클래스패스의 모든 마이그레이션이 순서대로 적용돼야 한다. " + "새 버전을 추가했다면 이 기대값도 함께 늘린다")
                    .containsExactly(
                            "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16", "17",
                            "18", "19", "20", "21");
        }

        @Test
        @DisplayName("V1 이 만든 스키마 위에 V2~V21 이 얹힌다")
        void schemaChainIsComplete() {
            if (!tableExists("member")) {
                fail("member 테이블이 없다 — V1 이 적용되지 않았다");
            }
            assertThat(tableExists("semester")).isTrue();
            assertThat(tableExists("event_publication")).isTrue();

            // V2 가 semester 에 얹은 감사 컬럼
            assertThat(columnExists("semester", "created_at")).isTrue();
            // V4 가 member 에 얹은 OIDC 컬럼
            assertThat(columnExists("member", "oauth_provider")).isTrue();
            // V5 가 event_publication 에 얹은 상태 컬럼
            assertThat(columnExists("event_publication", "status")).isTrue();

            // V6 의 결과 — V1 은 boj_handle 을 가진 pre-Flyway 스키마이므로,
            // 여기서 개명이 실제로 수행돼야만 이 단언이 통과한다.
            assertThat(columnExists("member", "linear_solve_handle")).isTrue();
            assertThat(columnExists("member", "boj_handle"))
                    .as("V6 가 실제로 개명을 수행했어야 한다 — 옛 이름이 남아 있으면 rename 이 돌지 않은 것이다")
                    .isFalse();
            assertThat(columnExists("semester_member", "linear_solve_handle")).isTrue();

            // V7 의 결과 — lower(linear_solve_handle) 유니크 인덱스
            assertThat(indexExists("ux_member_linear_solve_handle")).isTrue();

            // V8 의 결과 — 레이팅 v2 테이블. 구 rating 은 손대지 않은 아카이브라 함께 남아 있어야 한다.
            assertThat(tableExists("rating_v2")).isTrue();
            assertThat(columnExists("rating_v2", "stats_cursor_at")).isTrue();
            assertThat(indexExists("ux_rating_v2_member")).isTrue();
            assertThat(tableExists("rating"))
                    .as("구 rating 은 아카이브다 — v2 도입이 이를 지우지 않는다")
                    .isTrue();

            // V9 의 결과 — 점수 v2 테이블. 구 테이블과 달리 (시즌|이벤트, 학기회원) 유니크 제약이 있다.
            assertThat(tableExists("season_score_v2")).isTrue();
            assertThat(tableExists("event_score_v2")).isTrue();
            assertThat(columnExists("season_score_v2", "semester_member_id")).isTrue();
            assertThat(columnExists("event_score_v2", "semester_member_id")).isTrue();
            assertThat(indexExists("ux_season_score_v2_season_member")).isTrue();
            assertThat(indexExists("ux_event_score_v2_event_member")).isTrue();
            assertThat(tableExists("season_score")).isTrue();
            assertThat(tableExists("event_score")).as("구 점수 테이블도 아카이브다").isTrue();

            // V11 의 결과 — lecture 에 인라인된 Assignment 의 파싱된 과제 ID 두 개.
            // 자동 채점을 지우면서(#192) 엔티티 매핑에서는 빠졌지만 컬럼은 지우지 않았다(additive 규칙).
            assertThat(columnExists("lecture", "required_assignment_id")).isTrue();
            assertThat(columnExists("lecture", "practice_assignment_id")).isTrue();
            assertThat(columnExists("lecture", "required_problem_url"))
                    .as("URL 은 과제 링크로 계속 쓴다")
                    .isTrue();

            // V14 의 결과 — 접두사 부착 전 원값 백업. 빈 DB 에서는 비어 있지만 테이블은 있어야 한다.
            // 이 테이블이 Hibernate 매핑에 없다는 점도 함께 검증된다 — 컨텍스트가 ddl-auto:validate 로 떴다.
            assertThat(tableExists("member_legacy_google_backup")).isTrue();
            assertThat(columnExists("member_legacy_google_backup", "backed_up_at"))
                    .isTrue();
        }

        /**
         * 첫 회원 번호를 실제로 받아 본다.
         *
         * <p>이 DB 는 매 실행마다 새로 만들고 테스트 트랜잭션이 끝나면 행이 롤백되므로 실데이터에 영향이 없다. 시퀀스 값은 롤백되지 않지만 다음 실행에서 DB
         * 째로 다시 만든다. dev 사본(시나리오 A)에서는 번호를 소모하지 않도록 시퀀스 정의만 본다.
         */
        @Test
        @Order(1)
        @DisplayName("빈 DB 에서 처음 넣은 member_v3 행의 번호가 1,000,000 이다")
        void firstMemberV3NumberIsOneMillion() {
            Long firstId = jdbcTemplate.queryForObject(
                    "INSERT INTO member_v3 (solvedac_user_id, member_role) VALUES (1, 'GUEST') RETURNING member_v3_id",
                    Long.class);

            assertThat(firstId).isEqualTo(1_000_000L);
        }

        @Autowired
        private MemberV3Service memberV3Service;

        @Autowired
        private MemberV3Repository memberV3Repository;

        /** 영속성 컨텍스트가 아니라 DB 에 실제로 적힌 값. */
        private Map<String, Object> handleRow(Long memberId) {
            return jdbcTemplate.queryForMap(
                    "SELECT handle, handle_stale_at FROM member_v3 WHERE member_v3_id = ?", memberId);
        }

        /**
         * 핸들 이동이 실제 PostgreSQL 의 {@code ux_member_v3_handle}({@code lower(handle)} 유니크)을 통과하는지 본다.
         *
         * <p>H2 는 이 함수 인덱스를 만들지 않아 단위 테스트로는 잡히지 않는다. 기존 회원 둘이 핸들을 주고받는 경우가 가장 까다롭다. 핸들을 비우는
         * UPDATE 가 새 핸들을 쓰는 UPDATE 보다 먼저 나가지 않으면 같은 핸들 두 개가 잠깐 공존해 막힌다. 테스트 트랜잭션은 끝나면 롤백된다.
         */
        @Test
        @DisplayName("기존 회원 둘이 핸들을 주고받아도 lower(handle) 유니크 인덱스에 걸리지 않는다")
        void handleSwapPassesUniqueIndex() {
            MemberV3 alpha = memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(101L, "alpha"));
            MemberV3 beta = memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(102L, "beta"));

            // beta 계정이 solved.ac 에서 핸들을 ALPHA 로 바꾸고 먼저 로그인한다.
            memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(102L, "ALPHA"));
            // alpha 계정은 비어 있던 beta 를 가져간다.
            memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(101L, "beta"));
            memberV3Repository.flush();

            Map<String, Object> alphaRow = handleRow(alpha.getId());
            assertThat(alphaRow.get("handle")).isEqualTo("beta");
            assertThat(alphaRow.get("handle_stale_at"))
                    .as("다시 핸들을 얻으면 stale 표시를 지운다")
                    .isNull();
            assertThat(handleRow(beta.getId()).get("handle")).isEqualTo("ALPHA");
        }

        @Test
        @DisplayName("새 계정이 대소문자만 다른 옛 핸들을 가져가면 옛 회원의 핸들이 먼저 비워진다")
        void newAccountTakesOverHandle() {
            MemberV3 holder = memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(201L, "tourist"));

            MemberV3 claimer = memberV3Service.fetchOrCreateFromSolvedAc(new SolvedAcMemberInfo(202L, "Tourist"));
            memberV3Repository.flush();

            Map<String, Object> holderRow = handleRow(holder.getId());
            assertThat(holderRow.get("handle")).isNull();
            assertThat(holderRow.get("handle_stale_at")).isNotNull();
            assertThat(handleRow(claimer.getId()).get("handle")).isEqualTo("Tourist");
        }
    }
}
