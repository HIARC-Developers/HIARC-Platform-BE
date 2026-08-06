# db/migration

Flyway 마이그레이션. 기동 시 `FlywayMigrationInitializer` 가 `EntityManagerFactory` 보다 먼저
실행되므로, 마이그레이션이 끝난 스키마를 Hibernate `validate` 가 검증한다.

## 규칙

- 파일명은 `V{번호}__{설명}.sql`. 번호는 이어서 올린다.
- **한 번 적용된 파일은 절대 수정하지 않는다.** `validate-on-migrate: true` 라 체크섬이
  바뀌면 기동이 실패한다. 고칠 게 있으면 새 버전 파일을 추가한다.
- 롤백은 이미지 태그를 되돌리는 것뿐이고 **DB 는 되돌아가지 않는다**(롤백 워크플로 없음,
  [.claude/DEPLOYMENT.md](../../../../.claude/DEPLOYMENT.md)). 따라서 이전 이미지에서도
  동작하는 **additive 변경**만 넣는다.
- 개발 서버 DB 는 과거 `ddl-auto: update` 로 운영돼 일부 객체가 이미 존재한다.
  `IF NOT EXISTS` / `DO $$ ... EXCEPTION WHEN duplicate_object THEN NULL; END $$;` 로
  **멱등하게** 작성한다.
- 테스트는 H2 `create-drop` 을 쓰고 Flyway 가 꺼져 있다(`src/test/resources/application.yml`).
  즉 이 SQL 은 CI 에서 검증되지 않는다 — 아래 스크래치 DB 절차로 직접 확인할 것.

## 적용 대상

| 환경 | 프로필 | 동작 |
|---|---|---|
| 운영 | `prod` | 기존 DB → `baseline-on-migrate` 가 V1 을 건너뛰고 V2 부터 적용 |
| 개발 서버 | `test` | 위와 동일. 이미 존재하는 객체는 멱등 처리로 no-op |
| 테스트 | (H2) | Flyway 비활성. Hibernate `create-drop` |
| 로컬 | `local` | `application.yml` 에서 Flyway 비활성. datasource 설정이 없어도 클래스패스의 H2 로 폴백한 DataSource 빈이 생기므로 명시적으로 꺼야 한다 |

## ⚠️ V1 은 아직 없다

`V1__baseline_schema.sql` = **Flyway 도입 시점의 운영 스키마 전체**. 아직 만들지 않았다.

기존 DB(운영·개발 서버)는 `baseline-on-migrate` 가 V1 을 건너뛰므로 지금 상태로도 정상
동작한다. 다만 **빈 DB 에서는 V2 가 `semester` 테이블을 찾지 못해 실패**한다.

만들려면 운영 DB 에서 덤프를 뜬다(엔티티 생성 DDL 이 아니라 실물 기준 — 엔티티에 `@Table`
이 하나도 없어 이름이 전부 암묵 네이밍이고, MySQL → PostgreSQL 이관 이력도 있다):

```bash
pg_dump --schema-only --no-owner --no-privileges --no-comments \
  -h "$POSTGRESQL_HOST" -p "$POSTGRESQL_PORT" \
  -U "$POSTGRESQL_USER" -d "$POSTGRESQL_DATABASE" > prod-schema.sql
```

pg_dump 헤더(`SET`, `SELECT pg_catalog.set_config`)와 `OWNER TO` 를 걷어내고 `public` 스키마
객체만 남긴다.

## 검증 (스크래치 PostgreSQL)

운영 배포 전에 반드시 한 번 돌린다. 마이그레이션 실패는 컨테이너 기동 실패로 이어진다.

```bash
docker run --rm -d --name hiarc-flyway-check \
  -e POSTGRES_PASSWORD=verify -e POSTGRES_DB=hiarc -p 55432:5432 postgres:16

# 운영 상태 재현: V1 을 Flyway 없이 직접 적용 (flyway_schema_history 가 없는 비어 있지 않은 스키마)
psql "postgresql://postgres:verify@localhost:55432/hiarc" -f V1__baseline_schema.sql

# 기동 → baseline-on-migrate 가 V1 을 건너뛰고 V2 이후를 적용한 뒤 Hibernate validate
POSTGRESQL_HOST=localhost POSTGRESQL_PORT=55432 POSTGRESQL_DATABASE=hiarc \
POSTGRESQL_USER=postgres POSTGRESQL_PASSWORD=verify \
./gradlew bootRun --args='--spring.profiles.active=prod'
```

기동에 성공하면 운영에서도 성공한다. 이력 확인:

```sql
SELECT installed_rank, version, description, type, success
FROM flyway_schema_history ORDER BY installed_rank;
```

> Supabase 를 직접 대상으로 삼을 때는 **커넥션 포트**를 확인할 것. Flyway 는 세션 수준
> advisory lock 을 잡으므로 transaction mode 풀러(6543)에서는 실패하거나 매달릴 수 있다.
> 세션 풀러 / 직접 연결(5432)을 쓰거나, `spring.flyway.url` 로 마이그레이션 전용 URL 을 준다.
