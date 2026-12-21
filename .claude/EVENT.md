# EVENT.md

HIARC-Platform-BE의 도메인 이벤트 전략 가이드입니다. (refactor/148-ddd-lite에서 도입)

---

## 개요

크로스 도메인 **쓰기 전파·부수효과**를 도메인 이벤트로 처리합니다:

- 크로스 모듈 **읽기는 직접 리포지토리 호출을 유지**하고, **상태 전파(쓰기)만 이벤트**로 처리한다 — 이 구분이 설계의 중심.
- 발행 트랜잭션 커밋 후 `@ApplicationModuleListener`가 별도 트랜잭션에서 비동기 처리.
- Spring Modulith 이벤트 레지스트리(`event_publication` 테이블)로 발행 이력을 영속화하고, `EventRetryManager`로 유실을 재제출.
- 외부 메시징 시스템(RabbitMQ/Kafka)은 사용하지 않음.

### 구현 기술

```gradle
implementation platform('org.springframework.modulith:spring-modulith-bom:2.0.7')
implementation 'org.springframework.modulith:spring-modulith-starter-jpa'
```

- 백엔드는 **events-jpa**다 — `application-modulith.yml`의 `spring.modulith.events.jdbc.schema-initialization.enabled`는
  JDBC 레지스트리(events-jdbc) 전용 속성으로 본 구성에서는 **무동작**이다(운영 반영 주의 참조).
- `completion-mode: update` — 완료된 발행 행을 삭제하지 않고 `completion_date`만 기록(이력 보존).
- `republish-outstanding-events-on-restart: false` — 재시작 republish 대신 `EventRetryManager`가 재제출을 담당.
- ApplicationModules 검증·actuator·observability는 사용하지 않는다(아래 D5 참조).

---

## 이벤트 카탈로그

| 이벤트 | 페이로드 (ID만) | 발행자 (전략) | 리스너 | 멱등성 근거 |
|---|---|---|---|---|
| `SemesterClosedEvent` | `semesterId` | `SemesterRolloverScheduler` (서비스 publishEvent) | 당장 없음 — 확장점. 리스너가 없으면 레지스트리에 행도 남지 않는다 | n/a |
| `SemesterStartedEvent` | `semesterId` | `SemesterRolloverScheduler` (서비스 publishEvent) | `member/application/handler/SemesterEventHandler` | 전량 재계산 — 재실행 안전 |
| `SemesterMemberStatusChangedEvent` | `semesterMemberV3Id, memberV3Id, status` | `SemesterMemberV3.updateApplicationStatus` (registerEvent + 호출부 명시적 save)<br>`AdminStudyService.createStudy` (서비스 publishEvent — 스터디장 자동 승급) | `SemesterEventHandler` | `role = f(adminRole, status)` 순수 파생 — 재실행 안전 |
| `SemesterMemberAdminRoleChangedEvent` | `semesterMemberV3Id, memberV3Id` | `AdminMemberService.createAdmin/updateAdmin/deleteAdmin` (서비스 publishEvent) | `SemesterEventHandler` | 동일 순수 파생 + 직책 복사 — 재실행 안전 |
| `SemesterMemberApprovedEvent` | `semesterMemberV3Id, memberV3Id` | `SemesterMemberApprovalPublisher.publishIfApproved` 를 통해<br>`AdminRecruitmentService.updateRecruitingMember`, `AdminMemberService.createAdmin`, `AdminStudyService.createStudy`, `AuthService.signup` (서비스 publishEvent) | `rating/application/handler/SemesterMemberApprovedEventHandler` — 지금도 승인 상태이고 진행 중인 학기일 때만 회원을 레이팅 갱신 큐 맨 앞에 넣는다 | 학회원 기록을 다시 읽어 판정한다. 큐가 같은 회원을 한 번만 기다리게 하므로 재실행 안전 |
| `MemberHandleExpiredEvent` | `memberV3Id, handle` | `MemberRatingRecorder.recordHandleExpired` (서비스 publishEvent) — 레이팅 갱신 큐가 solved.ac 에서 핸들 404 를 받았을 때 | `member/application/handler/RatingEventHandler` — 지금 핸들이 조회에 쓴 핸들과 같을 때만 `handle_stale_at` 을 남긴다 | 지금 핸들과 다르면 아무것도 하지 않고, 이미 남은 시각은 지킨다 — 재실행 안전 |

- 이벤트 record 위치: `domain/<ctx>/domain/event/`, 네이밍: `[엔티티][과거형동사]Event`.
- **#196 신원 전환.** 학기 회원 이벤트 세 종류의 번호는 `semester_member_v3`·`member_v3` 번호이고 필드 이름도
  `semesterMemberV3Id`·`memberV3Id` 로 바꿨다. 전환 전에 기록된 미완료 발행은 구 번호를 담고 있어(필드 이름이 달라 역직렬화하면 null,
  같아도 `semester_member_v3` 번호가 1부터라 구 번호와 겹친다) V21 이 완료 처리한다. 레코드 이름은 그대로라 `event_type` 은 바뀌지 않는다.
- **페이로드는 ID만** 담는다(엔티티 금지). 길이 제약이 근거는 아니다 — `event_publication.serialized_event`는
  **TEXT**다(V3 `:27-29`가 varchar(255)에서 넓혔다). ID-only는 **컨벤션**으로 지킨다: 페이로드에 상태를 실으면
  리스너가 낡은 스냅샷으로 동작해 재시도 멱등성이 깨진다.
  삭제된 엔티티의 식별자가 리스너에 필요하면 **엔티티가 아니라 식별자**를 함께 싣는다. 컨벤션에 어긋나지 않는다.
  `MemberHandleExpiredEvent` 의 `handle` 도 같은 경우다. 회원 상태의 스냅샷이 아니라 "어느 핸들로 조회했는가"라서,
  리스너가 지금 핸들과 비교해 그사이 다시 로그인한 회원을 건드리지 않는다.
- 핸들러 네이밍: 크로스 도메인 내부 핸들러는 `*EventHandler`, 외부 시스템 연동 리스너는 `*EventListener`.
  LinearSolve 연동 리스너 셋(팀 자동 가입·스터디 프로비저닝·공지 동기화)은 #192 에서 지웠다. 그 리스너 앞으로
  남은 미완료 발행은 V15 가 완료 처리한다.

### 이벤트로 만들지 않는 것 (명시 목록 — 추가 이벤트화 금지)

1. **레이팅 점수 체인** (`RatingV3`/`SeasonScoreV3`/`EventScoreV3`/`SolvedProblemV3`) — rating 모듈 내부. 회원 한 명의 규칙은
   엔티티 메서드에, 여러 애그리거트를 함께 보는 계산은 `SolvedProblemScoringPolicy`·`RatingTierPolicy` 에 둔다.
2. **공지 CRUD** — 같은 요청에서 응답값이 필요한 커맨드 → M5 소유권 이관으로 해결(`InstructorAnnounceService`).
3. **조회 집계** (`ScheduleService`, `MemberService` 프로필 조합 등) — 읽기는 직접 리포지토리 호출 유지.
4. **레이팅 생성** — 갱신 큐가 회원을 처음 처리할 때 `RatingV3` 를 만든다. 회원 생성·승인 때 이벤트로 만들지 않는다.
5. **가입 완료 시 SemesterMember 생성** (`AuthService`) — 사용자가 응답에서 즉시 결과를 봐야 하는 동기 흐름.
   단 이는 **생성 자체를 동기로 두라는 뜻**이며, 생성 뒤에 얹는 부수효과까지 금지하지는 않는다 — 군휴학 자동 승인은
   `SemesterMemberApprovalPublisher.publishIfApproved` 로 `SemesterMemberApprovedEvent` 를 발행한다(응답 값에
   영향을 주지 않는 별개의 부수효과다).
6. **레이팅 갱신 큐** (`RatingRefreshQueue`) — 인메모리 유지(D4): 15분 주기 재충전으로 유실 자가치유,
   이벤트화 시 completion-mode: update의 행 보존으로 event_publication 폭증. 승인 직후 우선 적재만
   `SemesterMemberApprovedEvent` 를 받아 큐에 넣는다(큐 자체를 이벤트로 바꾸지 않는다).

---

## 발행 전략 (3가지)

### 1. 엔티티 `registerEvent()` + 명시적 save (단일 엔티티 상태 전이)

```java
// SemesterMemberV3.java — BaseEntity(AbstractAggregateRoot) 상속 전제
public void updateApplicationStatus(ApplicationStatus applicationStatus) {
    updateApplicationStatusOnly(applicationStatus);
    registerEvent(new SemesterMemberStatusChangedEvent(this.id, this.member.getId(), applicationStatus));
}
```

**함정: 이벤트는 명시적 `repository.save()` 시점에만 발행된다. dirty checking만으로는 발행되지 않는다.**
호출부에 반드시 save를 추가할 것 (`AdminRecruitmentService` 참조). 이 함정은
`SemesterEventHandlerTest.dirtyCheckingOnly_doesNotPublish`로 회귀 고정되어 있다.

### 2. 서비스 레벨 `ApplicationEventPublisher.publishEvent()` (배치성 흐름)

```java
// SemesterRolloverScheduler.java — 스케줄러/배치처럼 엔티티 단위 save 시점이 없는 흐름
eventPublisher.publishEvent(new SemesterClosedEvent(current.getId()));
```

발행 트랜잭션 안에서 호출해야 레지스트리에 영속화된다(트랜잭션 밖 발행 금지).

### 3. JPA 라이프사이클 콜백 (`@PostPersist` 등 — 향후)

엔티티 생성/삭제 시점 발행이 필요해지면 사용한다. 현재 사용처 없음.

### 선택 기준

| 상황 | 전략 |
|---|---|
| 의도 메서드에 의한 단일 엔티티 상태 전이 | 1. registerEvent + save |
| 스케줄러·배치 등 여러 엔티티를 다루는 서비스 흐름 | 2. 서비스 publishEvent |
| **타 애그리거트 반영이 조건부**인 흐름 (예: 현재 학기일 때만) | 2. 서비스 publishEvent + 명시 가드 |
| 엔티티 생성/삭제 자체가 트리거 | 3. 라이프사이클 콜백 |

### 현재 학기 가드 (SemesterMember 계열 이벤트 공통 규칙)

**회원 등급은 "현재 학기의 `SemesterMemberV3` 기록"에서만 파생된다.** 따라서 `SemesterMemberV3` 상태를 바꾸더라도
그 학기가 현재 학기가 아니면 이벤트를 발행하지 않는다 — 과거/미래 학기 기록으로 `MemberV3`를 오염시키지 않기 위함이다.

| 발행자 | 가드 |
|---|---|
| `AdminRecruitmentService.updateRecruitingMember` | 학기 날짜 비교 → 현재 학기면 `updateApplicationStatus`(발행), 아니면 `updateApplicationStatusOnly`(미발행) |
| `AdminMemberService` (create/update/deleteAdmin) | `isCurrentSemester(semester)` |
| `AdminStudyService.createStudy` | `isCurrentSemester(semester)` |

엔티티 `registerEvent`(전략 1)로는 이 가드를 표현하기 어렵다(팩토리 생성 경로가 이벤트를 등록하지 않고, 발행이
호출부의 save 유무에 암묵적으로 좌우된다). 조건부 반영에는 **서비스 레벨 발행 + 명시 if**를 쓴다.

> 호출부에서 dirty checking으로만 갱신한 엔티티라도 핸들러는 커밋 후 별도 트랜잭션에서 **DB를 재조회**하므로
> 최신 값을 읽는다 — 서비스 레벨 발행 시에는 명시적 save가 필요 없다.

> **예외 — `SemesterMemberApprovedEvent` 에는 이 가드를 두지 않는다.** 가드의 근거는 "회원 등급이 현재 학기 기록에서만
> 파생되어야 한다"이지, 학기 밖 상태 변화를 숨기라는 뜻이 아니다. 이 이벤트는 등급이 아니라 **승인 사실 자체**를 알린다.
> 가드를 얹으면 과거·미래 학기 승인이 통째로 누락되고, 반대로 기존 `SemesterMemberStatusChangedEvent` 의 가드를 풀면
> 과거 학기 기록으로 `MemberV3.memberRole` 이 오염된다. 그래서 **이벤트를 분리**했고, 발행 판정은
> `SemesterMemberApprovalPublisher` 한 곳에만 둔다(발행 지점이 4개 서비스 7곳, 승인 경로로는 11가지라 판단이 흩어지면 되돌려진다).
>
> 지금 받는 쪽은 레이팅 우선 갱신(`SemesterMemberApprovedEventHandler`)이다. 어느 학기 승인에 반응할지는 이 핸들러가
> 학회원 기록을 다시 읽어 정한다(지금도 승인 상태이고 진행 중인 학기일 때만). 발행 쪽에 가드를 더하거나 레이팅 전용
> 이벤트를 새로 만들지 않는다.

---

## 이벤트 처리 (@ApplicationModuleListener)

```java
@ApplicationModuleListener
public void handleSemesterStarted(SemesterStartedEvent event) { ... }
```

`@ApplicationModuleListener` = `@Async` + `@TransactionalEventListener(AFTER_COMMIT)` + `@Transactional(REQUIRES_NEW)`:

- 발행 트랜잭션이 **커밋된 후**, 별도 스레드·별도 트랜잭션에서 실행된다.
- 발행 시 `event_publication`에 리스너별 행이 생기고, 처리 성공 시 `completion_date`가 기록된다.
- 실패(예외) 시 행이 미완료로 남아 `EventRetryManager`가 재제출한다.

### 핸들러 멱등 규칙 (필수)

레지스트리 재시도·재제출로 **핸들러는 중복 호출될 수 있다**. 모든 핸들러는:

1. **현재 DB 상태로부터 순수 파생 또는 전량 재계산**으로 작성한다 — 이벤트 페이로드의 스냅샷 값에 의존하지 않는다.
   (예: `SemesterEventHandler`는 event.status가 아닌 semesterMember의 현재 상태로 등급을 파생)
   파생 규칙은 `MemberRolePolicy` 한 곳에만 둔다 — 서비스 계층에 `MemberRole.ADMIN`/`REGULAR` 같은 리터럴을
   직접 쓰지 않는다(P1에서 제거된 안티패턴).
2. 대상이 없는 등 재실행이 무의미하면 **예외를 던지지 말고 warn 로깅 후 조용히 반환**한다(재제출 루프 방지).
3. **이벤트 순서는 보장되지 않는다** — 순서에 무관하게 최종 상태로 수렴하도록 작성한다.
   (현재 핸들러는 모두 "현재 상태로부터 재계산"이라 순서 무관 수렴)
4. **외부 연동 리스너(`*EventListener`)는 실패를 두 부류로 나눈다** — 재시도로 해소될 수 있는 것만 예외를 던진다.
   `EventRetryManager`는 5초 폴링이고 `completion-mode: update`라 행이 지워지지 않으므로, 재시도해도 결과가 같은
   오류까지 던지면 같은 실패를 영원히 반복하며 레지스트리만 부푼다. 판정은 한 곳에 모아 둔다.
   이 규칙을 따르던 `LinearSolveRetryPolicy` 는 LinearSolve 연동 리스너와 함께 #192 에서 지웠다. 외부 연동
   리스너를 다시 만들면 같은 판정기를 함께 둔다. 아래 표는 그때 쓰던 분류다.

   | 부류 | 예 | 처리 |
   |---|---|---|
   | 재시도한다 | `LINEARSOLVE_RATE_LIMITED`, `LINEARSOLVE_API_ERROR`(5xx·네트워크), `LINEARSOLVE_UNAUTHORIZED`(토큰 만료), 그 밖의 모르는 예외 | 예외를 던져 미완료로 남긴다 |
   | 재시도하지 않는다 | `LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH`, `LINEARSOLVE_FORBIDDEN`, `LINEARSOLVE_NOT_FOUND`, `LINEARSOLVE_INVALID_REQUEST`(422), `LINEARSOLVE_CONFLICT`(409), `LINEARSOLVE_ENDPOINT_UNAVAILABLE`, `LINEARSOLVE_TOO_MANY_HANDLES`, `LINEARSOLVE_INVALID_RANGE` | 실패를 기록하고 `error` 로그만 남긴 뒤 정상 반환 |

   모르는 예외를 재시도 쪽에 두는 것은 의도적이다 — 재시도는 낭비로 끝나지만 잘못 포기하면 동기화가 조용히 빠진다.

   > ⚠️ **판정을 리스너에서 하면 안 된다.** 서비스의 `@Transactional` 메서드가 예외를 던지는 순간 참여 중인 트랜잭션이
   > rollback-only로 표시되므로, 리스너가 그 예외를 잡아 정상 반환하면 커밋 시점에 `UnexpectedRollbackException`이
   > 터져 결국 재시도를 막지 못한다. 삼키는 지점은 **예외가 트랜잭션 경계를 넘기 전**, 즉 서비스 안이어야 한다.

### 비동기 컨텍스트 감사(Auditing)

`JpaConfig.AuditorAwareImpl`은 미인증 시 `Optional.empty()`를 반환한다 — 핸들러·스케줄러가 감사자 없이
엔티티를 저장할 수 있다(created_by/modified_by는 null로 남음).

---

## 재시도 전략 (EventRetryManager)

`global/modulith/EventRetryManager.java` — gdsc 패턴:

| 동작 | 주기 | 대상 |
|---|---|---|
| 재제출 (`resubmitIncompletePublications`) | 5초 (fixedDelay) | 발행 후 **10~30초** 경과한 미완료 이벤트 |
| DLQ warn 로깅 (재제출 안 함) | 60분 (fixedDelay) | 발행 후 **30초 초과** 미완료 이벤트 |

- 짧은 시간(수 초) 내 처리되는 핸들러를 상정한다. 장기 실행 작업을 핸들러에 넣지 말 것.
- 데드 레터는 별도 저장소로 이동하지 않는다 — `completion_date IS NULL` 행으로 추적하고 필요 시 수동 개입.

---

## 운영 반영 가이드 (Flyway 마이그레이션)

**수동 DDL은 더 이상 없다.** 아래 3건은 Flyway 마이그레이션으로 관리되며 기동 시 자동 적용된다.

| 마이그레이션 | 내용 |
|---|---|
| `V3__create_event_publication.sql` | `event_publication` 테이블 + `completion_date` 인덱스 |
| `V5__add_event_publication_status_columns.sql` | Modulith 2.0 이 추가한 `status`·`completion_attempts`·`last_resubmission_date` + 기존 행 백필 |
| `V2__add_semester_audit_columns.sql` | `semester`·`semester_member` 감사 4컬럼 + Member FK |

`event_publication` 의 현재 컬럼 구성(Modulith 2.0 기준):
`id`, `publication_date`, `completion_date`, `event_type`, `listener_id`, `serialized_event`,
`status`(`PUBLISHED`\|`PROCESSING`\|`COMPLETED`\|`FAILED`\|`RESUBMITTED`), `completion_attempts`, `last_resubmission_date`.

> Modulith 메이저 업그레이드는 라이브러리 엔티티(`DefaultJpaEventPublication`)의 매핑을 바꿀 수 있고,
> dev/prod 가 `ddl-auto: validate` 라 컬럼이 모자라면 **기동이 실패한다**. 업그레이드 시 엔티티 필드를
> 먼저 확인하고 additive 마이그레이션을 **코드보다 먼저** 배포할 것.

`src/main/resources/db/migration/` 에 있고, 작성 규칙은 같은 디렉터리의 `README.md`를 따른다.

> **주의 — `event_publication`은 자동 생성되지 않는다.**
> `application-modulith.yml`의 `spring.modulith.events.jdbc.schema-initialization.enabled: true`는
> **JDBC 백엔드 전용 속성**이라 무시된다. 실제 의존성은 `spring-modulith-starter-jpa`이고, 이 테이블은
> 라이브러리 엔티티(`DefaultJpaEventPublication`) 매핑에서 나온다. 즉 `ddl-auto`가 만들지 않으면 없고,
> 없으면 이벤트 발행이 조용히 실패한다. 이제 `V3`가 유일한 생성 지점이다.

`serialized_event`는 마이그레이션에서 `TEXT`로 만든다. Hibernate는 `String`을 `varchar(255)`로 만들지만
이벤트 JSON은 255자를 넘길 수 있고, Hibernate `validate`는 길이를 검사하지 않아 `TEXT`여도 통과한다.
(개발 서버에 남아 있던 `varchar(255)`도 `V3`가 함께 넓힌다.)

### 조회 SQL 예시

```sql
-- 미완료(처리 실패·지연) 이벤트
SELECT id, event_type, listener_id, publication_date
FROM event_publication
WHERE completion_date IS NULL
ORDER BY publication_date;

-- 최근 완료 이력 (completion-mode: update라 행이 보존됨)
SELECT event_type, listener_id, publication_date, completion_date
FROM event_publication
WHERE completion_date IS NOT NULL
ORDER BY completion_date DESC
LIMIT 50;
```

- `completion-mode: update`는 행을 삭제하지 않으므로 **테이블이 계속 자란다**. 이력이 부담되면 완료 행을
  주기적으로 아카이브/삭제하는 배치를 별도로 두면 된다(현재 이벤트 볼륨에서는 불필요).

---

## 테스트 방법

통합 테스트에서 비동기 리스너를 결정적으로 검증하는 하네스 (M0-5):

1. `IntegrationTestSupport`가 `app.async.enabled=false`로 운영 `AsyncConfig`를 끄고
   `TestSyncExecutorConfig`(@EnableAsync + `SyncTaskExecutor`)를 올린다 → 리스너가 커밋 직후 같은 스레드에서 동기 실행.
2. `@ApplicationModuleListener`는 AFTER_COMMIT에 발화하므로 `@Transactional` 테스트(기본 롤백)에서는
   **`TestTransaction.flagForCommit(); TestTransaction.end();`로 커밋을 강제**해야 한다.
3. 커밋된 데이터는 공유 H2를 오염시키므로 `@AfterEach`에서 정리한다
   (`event_publication` → 자식 테이블 → 부모 테이블 순 DELETE).
4. 검증: 상태 반영 + `SELECT COUNT(*) FROM event_publication WHERE completion_date IS NOT NULL`.

전체 예시는 `SemesterEventHandlerTest` 참조.

---

## 모듈 의존 컨벤션과 ApplicationModules 검증 생략 (D5)

### ApplicationModules verify()를 사용하지 않는 이유

member↔rating(`RatingV3`→`MemberV3` 연관 + member→rating `RatingQueryService` 사용) 등 **엔티티 레벨 순환**이 존재한다.
Modulith의 `ApplicationModules.verify()`는 순환을 허용하지 않으므로 FK→ID 대전환(범위 외) 전에는 통과가
불가능하다. gdsc도 동일하게 생략한다. 모듈 경계는 이 문서의 컨벤션과 코드 리뷰로 관리한다.

### 모듈 의존 규칙

- **읽기는 직접**: 다른 모듈의 리포지토리/QueryService 호출 허용. 사유를 주석으로 남긴다
  (예: `CommonStudyService`의 `AnnouncementRepository` — 조회 조합 전용).
- **쓰기는 이벤트**: 다른 모듈의 상태를 바꿔야 하면 이벤트를 발행하고 그 모듈의 핸들러가 처리한다.
  다른 애그리거트를 엔티티 내부에서 직접 변이하지 않는다(M3-B2에서 절단된 패턴).
- **크로스 컨텍스트 JPA 연관은 단방향이면 허용** (예: `Announcement`→`Study`, `SemesterMemberV3`→`MemberV3`).

### 허용 의존 방향 (주요 쌍)

| 방향 | 성격 | 비고 |
|---|---|---|
| announcement → study | 읽기(권한 검사·조회) + 쓰기(**`LectureCommandService` 위임만**) | 공지가 스터디에 종속되는 도메인 관계. 이슈 4에서 `LectureRepository` 직접 주입을 제거해 쓰기 경로를 서비스 하나로 좁혔다 |
| study → announcement | **읽기만** (공지 목록·상세 조합) | 쓰기는 M5에서 announcement로 이관 완료 |
| member ← semester | 이벤트 (Semester*Event 3종) | 등급 파생은 member 모듈 핸들러가 소유 |
| member → semester | `SemesterMemberV3` 직접 쓰기 + semester 컨텍스트 이벤트 **발행** | `AdminMemberService`가 학기별 운영진 직책을 기록하고, `MemberV3` 반영은 이벤트로 위임 |
| study → semester | `SemesterMemberV3` 생성 + 이벤트 **발행** | 스터디장 자동 승급 (`AdminStudyService`) |
| rating ↔ member | 엔티티 연관 + 읽기 | FK→ID 전환 전 잔여 순환 — 신규 쓰기 결합 추가 금지 |
| member ← rating | 이벤트 (`MemberHandleExpiredEvent`) | 핸들 404 를 받은 레이팅은 `member_v3` 에 쓰지 않는다. `handle_stale_at` 은 member 모듈 핸들러가 소유 |
| rating ← semester | 이벤트 (`SemesterMemberApprovedEvent`) + 읽기 | 승인 직후 우선 갱신. 적재 대상(현재 학기 승인 학회원)은 `SemesterMemberV3Repository` 로 직접 읽는다 |

> member/study 모듈이 semester 컨텍스트의 이벤트 record를 발행하는 것은, 이미 그 모듈들이 `SemesterMemberV3`를
> 직접 쓰고 있기 때문이다(발행자 = 사실을 만든 주체). `MemberV3` 등급 쓰기는 **반드시** member 모듈 핸들러가 소유한다.

### 선택 과제 (기록)

- `MemberV3`/`Study`의 BaseEntity 상속(D3에서 범위 제외) — 두 엔티티에서 `registerEvent`가 필요해지면
  감사 4컬럼 additive 추가와 함께 수행한다(DDL 형태는 위 「운영 반영 가이드」의 2번 항목 참조).

---

## 참고

- 스케줄러·비동기 처리: [SCHEDULER.md](./SCHEDULER.md)
- 도메인 컨벤션: [DOMAIN.md](./DOMAIN.md)
- 테스트 가이드: [TESTING.md](./TESTING.md)
- gdsc 참조 원본: `GDGoC Hongik/gdsc-server`의 `.claude/EVENT.md`, `global/modulith/EventRetryManager.java`
