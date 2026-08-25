# db/migration

Flyway 마이그레이션. 기동 시 `FlywayMigrationInitializer` 가 `EntityManagerFactory` 보다 먼저
실행되므로, 마이그레이션이 끝난 스키마를 Hibernate `validate` 가 검증한다.

## 규칙

- 파일명은 `V{번호}__{설명}.sql`. 번호는 이어서 올린다.
- **한 번 적용된 파일은 절대 수정하지 않는다.** `validate-on-migrate: true` 라 체크섬이
  바뀌면 기동이 실패한다. 고칠 게 있으면 새 버전 파일을 추가한다.
- 롤백은 이미지 태그를 되돌리는 것뿐이고 **DB 는 되돌아가지 않는다**(`production-redeploy.yml`
  워크플로가 되돌리는 것도 이미지뿐이다 — [.claude/DEPLOYMENT.md](../../../../.claude/DEPLOYMENT.md)).
  따라서 이전 이미지에서도 동작하는 **additive 변경**만 넣는다.
- 개발 서버 DB 는 과거 `ddl-auto: update` 로 운영돼 일부 객체가 이미 존재한다.
  `IF NOT EXISTS` / `DO $$ ... EXCEPTION WHEN duplicate_object THEN NULL; END $$;` 로
  **멱등하게** 작성한다.
- 테스트는 H2 `create-drop` 을 쓰고 Flyway 가 꺼져 있다(`src/test/resources/application.yml`).
  즉 **이 SQL 은 CI 에서 한 줄도 실행되지 않는다** — 마이그레이션을 추가·수정했으면
  아래 [검증](#검증) 절차를 반드시 직접 돌릴 것.

## 적용 대상

| 환경 | 프로필 | 동작 |
|---|---|---|
| 운영 | `prod` | 기존 DB → `baseline-on-migrate` 가 V1 을 건너뛰고 V2 부터 적용 |
| 개발 서버 | `test` | 위와 동일. 이미 존재하는 객체는 멱등 처리로 no-op |
| 테스트 | (H2) | Flyway 비활성. Hibernate `create-drop` |
| 로컬 | `local` | `application.yml` 에서 Flyway 비활성. datasource 설정이 없어도 클래스패스의 H2 로 폴백한 DataSource 빈이 생기므로 명시적으로 꺼야 한다 |
| 빈 DB | — | V1 부터 전량 적용. 재해복구·신규 환경·스크래치 검증이 밟는 경로 |

## V1 (베이스라인)

`V1__baseline_schema.sql` = **Flyway 도입 직전(2026-08-05) 운영 스키마 전체**.
출처는 `db/schema.sql` 로, repo 밖·git 밖에 있는 파일이라 **이 마이그레이션이 사실상 유일한
추적본**이다.

- **빈 DB 에서만 소비된다** — 재해복구, 신규 환경(staging 등), 스크래치 검증.
- **dev·prod 에서는 읽히지도 않는다.** `baseline-version: 1` 때문에 Flyway 가
  `version <= baseline` 인 마이그레이션을 체크섬을 읽기 전에 걸러낸다(실측 확인). 그쪽엔
  이미 `V1 BASELINE` 행이 있다.
- V1 뒤에 **V2~V7 이 실제로 적용된다**(no-op 이 아니다). 빈 DB 시나리오가 통과한다는 것은
  **"운영 스냅샷 + 전체 마이그레이션 = 현재 엔티티 매핑"** 이 성립한다는 뜻이다.

### 다시 떠야 한다면

원본이 있으면 그대로 복사한다. 없으면 **Flyway 도입 이전 시점 스냅샷**을 구해야 한다 —
현재 운영 DB 를 뜨면 V2 이후가 이미 반영돼 있어 같은 파일이 되지 않는다.

엔티티 생성 DDL 로 대체하지 말 것 — 엔티티에 `@Table` 이 하나도 없어 물리명이 전부 Hibernate
암묵 네이밍이고 MySQL → PostgreSQL 이관 이력도 있다. 반드시 실물 스키마를 덤프한다.

덤프에서 **반드시 걷어낼 것 3종**:

| 대상 | 이유 |
|---|---|
| `\restrict` / `\unrestrict` | psql 메타커맨드라 **Flyway 가 파싱하지 못한다** — 유일한 실질 blocker |
| `SET ...` 헤더 전부 | 불필요 |
| `SELECT pg_catalog.set_config('search_path', '', false);` | **제일 위험하다.** `is_local=false` 라 세션에 남아, 남겨 두면 뒤따르는 V2 의 unqualified `ALTER TABLE semester` 가 실패한다 |

`CREATE SCHEMA public;` 이 들어 있으면 `IF NOT EXISTS` 로 바꾼다 — 새로 만든 DB 에도 `public` 은
이미 있다. (2026-08-05 스냅샷에는 없다.)

> **부득이하게 현재 스키마로 대체해야 한다면** 그것도 동작은 한다 — V2~V7 이 전부 멱등이라
> 빈 DB 에서 V1 이 전체를 만들고 나머지가 no-op 으로 지나간다. 다만 그 경우 **빈 DB 시나리오가
> V2~V7 을 한 줄도 실행하지 않게 되어** 검증 가치가 크게 떨어진다. 최후의 수단으로만 쓴다.

## 검증

마이그레이션을 추가·수정한 커밋은 **반드시** 이걸 돌린다. 마이그레이션 실패는 컨테이너 기동
실패로 이어진다.

```bash
docs/local-db/reset.sh     # 기준 상태(V5 적용 + 실데이터)로 되돌린다 — 선행 필수
./gradlew migrationTest    # 시나리오 A(baselined) + B(빈 DB) 둘 다
```

두 시나리오가 **모두 green** 이어야 한다.

| 시나리오 | 대상 | 무엇을 잡는가 |
|---|---|---|
| A — baselined DB | 로컬 dev 사본 | dev·prod 에서 실제로 일어나는 일. 새 마이그레이션이 **현재 스키마 위에서** 도는지 |
| B — 빈 DB | 매번 drop/create | 체인이 **아무것도 없는 상태에서** 성립하는지. 과거 `ddl-auto: update` 가 만들어 둔 객체에 우연히 기대는 마이그레이션은 A 를 통과해도 여기서 걸린다 |

> **`reset.sh` 없이 반복하면 안 된다.** 이전 회차가 적용한 마이그레이션이 남아 있으면 Flyway 가
> "이미 적용됨" 으로 **조용히 통과**시킨다. 마이그레이션을 고쳐도 초록불이 뜨는, 가장 속기 쉬운
> 실패 모드다.

하니스는 `src/test/java/com/hiarc/hiarc/db/FlywayMigrationVerificationTest.java` 이고
`migration` 태그가 붙어 `test` 태스크에서 제외된다(로컬 검증 DB 가 없는 CI 에서 깨지면 안 된다).
로컬 DB 접속 정보와 리셋 절차는 `docs/local-db/README.md` 참고.

**`bootRun --spring.profiles.active=prod` 는 쓰지 않는다** — 로컬에서 기동되지 않는다.
`application-datasource.yml` 의 `spring.data.redis.host: redis` 가 환경변수가 아닌 하드코딩이고,
`issuer-uri` 가 비면 기동 시점 OIDC discovery 호출에서 실패한다. 위 하니스가 이를 대체한다.

> Supabase 를 직접 대상으로 삼을 때는 **커넥션 포트**를 확인할 것. Flyway 는 세션 수준
> advisory lock 을 잡으므로 transaction mode 풀러(6543)에서는 실패하거나 매달릴 수 있다.
> 세션 풀러 / 직접 연결(5432)을 쓰거나, `spring.flyway.url` 로 마이그레이션 전용 URL 을 준다.
