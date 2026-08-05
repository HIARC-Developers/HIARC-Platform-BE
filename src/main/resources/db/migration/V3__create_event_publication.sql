-- Spring Modulith 이벤트 레지스트리 테이블.
--
-- 의존성이 spring-modulith-starter-jpa 라 이 테이블은 라이브러리 엔티티
-- (org.springframework.modulith.events.jpa.updating.DefaultJpaEventPublication) 매핑에서 나온다.
-- application-modulith.yml 의 spring.modulith.events.jdbc.schema-initialization.enabled 는
-- JDBC 백엔드 전용 속성이라 여기서는 무시된다 — 즉 자동 생성되지 않는다.
--
-- 개발 서버·테스트는 ddl-auto 가 만들어 왔지만 운영(ddl-auto: none)에는 없었고,
-- 없으면 이벤트 발행이 조용히 실패한다.
--
-- 문자열 컬럼은 TEXT 로 만든다. Hibernate 는 String 을 varchar(255) 로 만들지만
-- serialized_event 는 이벤트 JSON 이라 255자를 넘길 수 있다.
-- Hibernate validate 는 길이를 검사하지 않으므로 TEXT 여도 통과한다.

CREATE TABLE IF NOT EXISTS event_publication (
    id               UUID NOT NULL,
    publication_date TIMESTAMP(6) WITH TIME ZONE,
    completion_date  TIMESTAMP(6) WITH TIME ZONE,
    event_type       TEXT,
    listener_id      TEXT,
    serialized_event TEXT,
    PRIMARY KEY (id)
);

-- 개발 서버는 ddl-auto 가 varchar(255) 로 만들어 두었다. 확장(축소 아님)이라 무해하고,
-- 이미 TEXT 면 no-op 이다.
ALTER TABLE event_publication ALTER COLUMN event_type TYPE TEXT;
ALTER TABLE event_publication ALTER COLUMN listener_id TYPE TEXT;
ALTER TABLE event_publication ALTER COLUMN serialized_event TYPE TEXT;

-- EventRetryManager 가 미완료 이벤트를 5초마다 폴링한다.
-- completion-mode: update 라 완료 행이 삭제되지 않아 테이블이 단조 증가하므로 인덱스가 필요하다.
CREATE INDEX IF NOT EXISTS ix_event_publication_completion
    ON event_publication (completion_date);
