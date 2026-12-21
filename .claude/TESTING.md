# TESTING.md

이 문서는 HIARC-Platform-BE 프로젝트의 테스트 현황과 작성 가이드를 설명합니다.

## 현황 (2026-07 기준)

테스트 스위트가 구축되어 있습니다 (#147 + refactor/148-ddd-lite):

- **도메인 단위 테스트** + **Mockito 서비스 테스트** + **@DataJpaTest 리포지토리(QueryDSL) 테스트** +
  **`ApiSmokeTest`(전역 MockMvc 스모크)** + **이벤트 핸들러 통합 테스트**(`SemesterEventHandlerTest`).
- `./gradlew clean build`가 Spotless 검사·전체 테스트·**JaCoCo instruction 50% 게이트**(`jacocoTestCoverageVerification`,
  `check`에 연결)를 실행합니다. 클래스를 삭제할 때는 대체 테스트를 같은 커밋에 추가해 게이트를 지키세요.
- 공용 지원: `support/IntegrationTestSupport`(전체 컨텍스트 + MockMvc + 외부 연동 @MockitoBean + 동기 실행 하네스),
  `support/TestSyncExecutorConfig`, `support/TestAuditingConfig`, `support/EntityPersister`, `support/fixture/*Fixture`
  (엔티티는 public 생성 경로가 없으므로 픽스처가 팩토리 + 의도 메서드 + 리플렉션 id 부여로 조립).

## 가용 도구 (build.gradle에 이미 포함)

| 라이브러리 | 용도 |
|-----------|------|
| JUnit Jupiter 6 (spring-boot-starter-test) | 테스트 프레임워크 |
| AssertJ (Boot BOM 관리, 현재 3.27.x) | 검증 (`assertThat`) |
| Mockito (starter-test 포함, 현재 5.20.x) | 목 객체 |
| spring-boot-starter-data-jpa-test | `@DataJpaTest`·`TestEntityManager`·`@AutoConfigureTestDatabase` (Boot 4 에서 별도 모듈) |
| spring-boot-starter-webmvc-test | `@AutoConfigureMockMvc`·`@WebMvcTest` (Boot 4 에서 별도 모듈) |
| spring-security-test | `@WithMockUser` 등 보안 테스트 |
| H2 (runtimeOnly) | 인메모리 DB |

Testcontainers는 **없습니다**.

---

## 테스트 작성 가이드 (제안)

> 아래는 확립된 컨벤션이 아니라, 현재 코드 구조에 맞춰 테스트를 추가할 때의 권장 방향입니다.

### 우선순위

1. **도메인 단위 테스트** (가장 가치 높고 저렴): 엔티티/VO의 비즈니스 로직은 순수 자바라 스프링 없이 테스트 가능
   - `Study.getStudyStatus()` — 모집/진행 기간별 상태 도출
   - `SemesterMemberV3.updateApplicationStatus()` — 상태 전이·알림 갱신 (역할 파생은 이벤트 핸들러 몫)
   - `DateRange` 등 VO의 기간 판정
2. **서비스 단위 테스트**: 리포지토리·`MemberUtil`을 Mockito로 목킹. 가드절(`GeneralException` 발생 조건) 검증에 집중
3. **통합 테스트**: `IntegrationTestSupport`를 상속 (test resources의 application.yml이 local 프로필 + H2를 구성)

### 주의사항

- `local` 프로필은 `datasource` 그룹을 포함하지 않으므로, 통합 테스트에는 `src/test/resources`에 H2 데이터소스를 정의한 테스트 전용 설정이 필요합니다.
- **통합 테스트는 Spring 컨텍스트 하나를 함께 씁니다.** `IntegrationTestSupport` 하위 클래스에 `@MockitoBean`·`@TestPropertySource`·`@DirtiesContext` 를 두면 컨텍스트 캐시 키가 달라져 컨텍스트를 하나 더 띄웁니다(로컬에서 하나에 0.5초 안팎). 목이나 프로퍼티는 다른 테스트의 동작을 바꾸지 않으면 `IntegrationTestSupport` 에 두고, 스텁은 각 테스트에서 겁니다 (`EmailVerificationIntegrationTest`, `HealthEndpointTest`).
- `test` 프로필은 **dev 서버 배포용**입니다 ([INFRASTRUCTURE.md](INFRASTRUCTURE.md)). 테스트 코드에서 `@ActiveProfiles("test")`를 쓰면 실제 PostgreSQL 환경변수를 요구하므로 사용하지 마세요.
- 인증이 필요한 로직은 `SecurityContextHolder` 기반 `MemberUtil`을 목킹하거나 spring-security-test의 `@WithMockUser(username = "<memberId>")`를 사용합니다 (`MemberUtil`은 `auth.getName()`을 memberId로 파싱).
- 스케줄러 로직(`RatingRefreshEnqueueScheduler`, `RatingRefreshWorker`, `SemesterRolloverScheduler`)은 `@Scheduled` 트리거와 무관하게 public 메서드를 직접 호출해 테스트합니다. 테스트 설정이 레이팅 적재 cron 을 `-` 로 끄고 워커 첫 틱을 1시간 뒤로 미뤄 두므로 큐는 테스트가 직접 넣고 꺼낼 때만 움직입니다. 큐 빈은 컨텍스트가 공유하므로 큐를 쓰는 테스트는 앞뒤로 비웁니다(`RatingRefreshEnqueueSchedulerTest`).
- **시간은 러너를 탑니다.** 테스트 JVM 의 기본 시간대는 `build.gradle` 의 `test { systemProperty 'user.timezone', 'Asia/Seoul' }` 가 고정합니다 — 고정하지 않으면 UTC 인 GitHub Actions 러너에서 `HiarcApplication` 의 `TimeZone.setDefault(Asia/Seoul)`(@PostConstruct)이 **기동 도중** 기본 시간대를 갈아끼워, 먼저 UTC 로 세션 시간대를 잡은 H2 와 어긋나면서 `LocalDate` 가 하루씩 밀려 저장됩니다.
- **학기 연도를 고정하면 날짜를 탑니다.** 코드가 오늘 날짜나 생성 시각(`createdAt`)으로 학기를 찾는 경로(`SemesterQueryService.findSemesterFrom`, 공지를 비STUDY 로 바꾸는 수정)를 거친다면 `createSemester(2026, FIRST)` 처럼 고정한 학기는 그 학기 기간에만 통과합니다. 이런 테스트는 `SemesterFixture.inProgressForToday()` 로 오늘이 속한 학기를 쓰세요. `AdminAnnounceServiceLectureTest` ⑥·⑥-b 가 2026-09-01 부터 이 이유로 실패했습니다.
- **H2 는 함수 인덱스를 만들지 않습니다.** `member_v3` 의 `lower(handle)` 유니크처럼 PostgreSQL 에서만 걸리는 제약은 단위·통합 테스트가 잡지 못합니다. 그런 동작은 `FlywayMigrationVerificationTest` 시나리오 B(빈 DB)에 넣고 `docs/local-db/reset.sh` 뒤 `./gradlew migrationTest` 로 확인합니다 (예: 핸들 주고받기). 시나리오 B 의 첫 회원 번호 검증은 시퀀스를 쓰는 다른 테스트보다 먼저 돌도록 `@Order(1)` 로 고정되어 있습니다.
- **구 회원이 섞인 화면은 V3 컬럼을 비운 행으로 만듭니다.** 테스트 스키마는 엔티티에서 만들어져 구 컬럼(`instructor_id` 등)이 읽기 전용 매핑이라 JPA 로는 채울 수 없습니다. `EntityPersister.rewindToLegacy` 가 네이티브 UPDATE 로 V3 컬럼을 비우고 구 컬럼을 채운 뒤 영속성 컨텍스트를 비웁니다 (`StudentRepositoryImplTest.MixedRoster`).
- **타임스탬프 정밀도도 러너를 탑니다.** `OffsetDateTime.now()` 는 리눅스에서 나노초, macOS 에서 마이크로초를 줍니다. 반면 컬럼은 `timestamp(6)`(PostgreSQL·H2 공통) 이라 마이크로초까지만 저장됩니다. DB 왕복 후 값이 같은지 볼 때는 `truncatedTo(ChronoUnit.MICROS)` 로 잘라서 넣으세요 (`RatingV3RepositoryTest.persistsRefreshState`).

### 이벤트 핸들러 통합 테스트 (@ApplicationModuleListener)

`IntegrationTestSupport`가 `app.async.enabled=false`로 운영 `AsyncConfig`를 끄고 `TestSyncExecutorConfig`
(@EnableAsync + `SyncTaskExecutor`)를 올려, 비동기 리스너가 **커밋 직후 같은 스레드에서 동기·결정적으로** 실행됩니다.

1. 리스너는 AFTER_COMMIT에 발화하므로 `@Transactional` 테스트(기본 롤백)에서는
   `TestTransaction.flagForCommit(); TestTransaction.end();`로 커밋을 강제합니다.
2. 커밋된 데이터는 공유 H2를 오염시키므로 `@AfterEach`에서 정리합니다 (`event_publication` → 자식 → 부모 순 DELETE).
3. 처리 완료는 `SELECT COUNT(*) FROM event_publication WHERE completion_date IS NOT NULL`로 검증합니다.

전체 예시는 `SemesterEventHandlerTest`, 배경 설명은 [EVENT.md](EVENT.md) 참조.

### 컨벤션 제안

- 위치: `src/test/java`에 프로덕션과 동일한 패키지 구조
- 클래스명: `{대상클래스}Test`
- 메서드: given-when-then 구조, 한국어 `@DisplayName` 허용
- 검증은 AssertJ `assertThat` / 예외는 `assertThatThrownBy(...).isInstanceOf(GeneralException.class)`

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [DOMAIN.md](DOMAIN.md) - 테스트 대상 도메인 로직 구조
- [DEPLOYMENT.md](DEPLOYMENT.md) - CI 검증 단계
- [EVENT.md](EVENT.md) - 이벤트 전략·핸들러 멱등 규칙
