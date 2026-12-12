# SCHEDULER.md

이 문서는 HIARC-Platform-BE 프로젝트의 스케줄링/배치 작업과 비동기 처리를 설명합니다.

## 설정

- `global/config/SchedulingConfig.java` — `@EnableScheduling`, `ThreadPoolTaskScheduler` 풀 크기 5, 스레드 접두사 `Scheduled-`
- `global/config/AsyncConfig.java` — `@EnableAsync`, `ThreadPoolTaskExecutor` core 1 / max 3 / queue 10, 접두사 `Async-`, 미처리 예외는 `GlobalAsyncExceptionHandler`가 로깅. `app.async.enabled=false`로 통째로 비활성화 가능(통합 테스트가 SyncTaskExecutor로 치환할 때 사용 — [TESTING.md](TESTING.md))
- 서버 타임존은 `HiarcApplication`에서 `Asia/Seoul`로 고정 → cron 표현식은 KST 기준

---

## 레이팅 갱신 큐 (RatingRefreshQueue)

`domain/rating/application/refresh/` — solved.ac API v4 로 학회원 레이팅을 갱신합니다. 티어와 풀이 반영을 큐 하나로 처리합니다.
`GET /users/{handle}` 한 번에 티어와 푼 문제 수가 함께 오므로 티어 전용 큐를 따로 두지 않습니다.

```
[15분마다]  RatingRefreshEnqueueScheduler.enqueueCycle()
              직전 주기 지표 한 줄(rating-cycle) → 현재 학기 승인 학회원을 큐 뒤에 넣음
              (핸들을 다시 확인해야 하는 회원은 빼고 skippedStale 로 센다)
[승인 직후]  SemesterMemberApprovedEventHandler → 큐 맨 앞에 넣음
[200ms마다]  RatingRefreshWorker.work()
              리미터가 배치를 허락할 때만 한 명을 꺼내 MemberRatingRefresher.refresh()
```

| 클래스 | 트리거 | 동작 |
|--------|--------|------|
| `RatingRefreshEnqueueScheduler` | cron `hiarc.rating.queue.enqueue-cron` (기본 `0 0/15 * * * *`) | 직전 주기 지표를 남기고 현재 학기 승인 학회원을 넣는다. 큐에 남은 인원이 있으면 지표 줄이 WARN 이다 |
| `RatingRefreshWorker` | `fixedDelay` `hiarc.rating.queue.worker-delay` (기본 200ms, 첫 틱도 같은 간격 뒤) | `SolvedAcRateLimiter.canAcquire(BATCH)` 일 때만 한 명을 꺼낸다. 요청 한도에 걸린 회원은 큐 맨 앞에 되돌린다 |
| `MemberRatingRefresher` | (워커가 호출) | 회원 한 명 갱신. 아래 순서 |
| `RatingBatchScheduler.resetDailyStatus()` | cron `0 0 6 * * *` | 일일 점수·스트릭 초기화 — JPQL 벌크 연산 (`RatingV3Repository.resetAllDailyScoreAndStreak`) |

큐(`RatingRefreshQueue`)는 인메모리입니다. 같은 회원은 한 번만 기다리고, 재시작으로 비어도 다음 적재 주기가 다시 채웁니다
([EVENT.md](EVENT.md) "이벤트로 만들지 않는 것" 6번). 실제 호출 속도는 워커 틱이 아니라 리미터의 `batch-per-second` 가 정합니다
([EXTERNAL.md](EXTERNAL.md) 7절).

### 회원 한 명 처리 순서

1. `MemberRatingRecorder.loadTarget` 으로 대상인지 다시 봅니다. 회원이 없거나, 핸들을 다시 확인해야 하거나(`MemberV3.needsHandleRecheck()`),
   현재 학기 승인 학회원이 아니면 solved.ac 를 부르지 않고 건너뜁니다.
2. `GET /users/{handle}`(BATCH)으로 티어와 푼 문제 수를 받습니다. `404` 면 회원 쪽에 `MemberHandleExpiredEvent` 를 알리고 끝냅니다.
3. 푼 문제 수가 지난번(`rating_v3.last_solved_count`)과 같으면 티어와 갱신 시각만 반영하고 끝냅니다. 처음 갱신하는 회원(`null`)은 다음 단계로 갑니다.
4. 활동 피드를 최신순으로 읽습니다(`SolvedActivityFeedReader`). `nextCursor` 를 `before` 로 넘기며 피드 커서(`feed_cursor_event_id`) 이하의
   이벤트나 반영 하한보다 오래된 이벤트에 닿으면 멈춥니다. 페이지는 회원당 `max-pages-per-member`(기본 20)까지만 읽고, 넘으면
   `rating-feed-truncated` WARN 을 남기고 읽은 데까지만 반영합니다.
5. 트랜잭션 하나(`MemberRatingRecorder.recordFeed`)에서 티어, 풀이 원장, 점수, 피드 커서, 푼 문제 수, 갱신 시각을 반영합니다.

반영 하한은 `max(학기 시작, 지금 - backfill-limit)`(기본 7일)입니다. 처음 관측한 회원도 이보다 오래된 풀이는 점수에 넣지 않습니다.

solved.ac 호출을 모두 끝낸 뒤에만 DB 에 씁니다. 중간에 요청 한도에 걸리면 쓴 것이 없으므로 회원을 큐 맨 앞에 되돌리기만 하면 됩니다.
장애·타임아웃·응답 형식 오류는 되돌리지 않고 다음 주기에 다시 들어오게 둡니다. solved.ac 가 앱 자격 증명을 거부하면(`401`·`403`) 남은 회원도
같은 이유로 실패하므로 워커가 이번 주기의 큐를 비우고 멈춥니다. 다음 적재 주기에 다시 시도하므로 자격 증명을 고치면 저절로 이어집니다.

### 점수 규칙

규칙은 v2 를 옮겼고 엔티티와 도메인 서비스에 있습니다([DOMAIN.md](DOMAIN.md) 도메인 서비스).

- 새로 푼 문제 하나의 점수는 문제 난이도의 `Tier.getTierRating()` 이고, 진행 중인 이벤트가 있으면 그 배율을 곱합니다. 같은 값을 이벤트 점수,
  시즌 점수, 레이팅(총점과 일일 점수)에 더합니다(`SolvedProblemScoringPolicy`).
- 풀이 원장(`solved_problem_v3`)에 이미 있는 문제는 다시 더하지 않습니다. 반영 전에 그 회원 원장에서 이번 문제들을 한 번에 읽어 거릅니다.
  같은 트랜잭션에서 유니크 위반을 잡고 넘어가면 트랜잭션이 rollback-only 가 되어 그 회원의 반영이 통째로 사라지기 때문입니다.
  유니크 제약은 마지막 방어선입니다.
- `unsolved` 는 같은 원장 행의 `unsolved_at` 만 채우고 점수는 빼지 않습니다. 그 문제를 다시 풀면 표시만 지우고 점수는 다시 더하지 않습니다.
- 티어를 점수보다 먼저 반영합니다. 일일 스트릭 임계가 티어를 따르기 때문입니다.
- 시즌·이벤트를 연 뒤 승인된 학회원이면 갱신기가 시즌·이벤트 점수 행을 만듭니다. 시즌·이벤트를 열 때 그때의 승인 학회원 행은 관리자 API 가
  같은 트랜잭션에서 만듭니다.

### 디비전 동결 (시즌 중)

티어는 언제든 갱신되지만 **`RatingV3.division`은 시즌 중에는 바뀌지 않습니다.** `RatingTierPolicy` 가 시즌 진행 중이면 디비전을 시즌 스냅샷
(`SeasonScoreV3.division`)에 묶고, 시즌이 끝나면 다음 갱신부터 티어 기준(`Tier.toDivision()`)으로 따라잡습니다. 스냅샷은 그 시즌에 처음 관측한
티어로 한 번만 정해지고 `SeasonScoreV3.updateDivision` 이 덮어쓰기를 막습니다. 티어는 늘 방금 받은 `GET /users/{handle}` 값이라 낡은 티어로
굳을 일이 없습니다.

### 06:00 일일 초기화와 겹칠 때

`resetDailyStatus()` 는 `rating_v3` 전체에 벌크 UPDATE 를 겁니다. 갱신기가 쓰는 트랜잭션은 레이팅 행을 `SELECT ... FOR UPDATE`
(`RatingV3Repository.findForUpdateByMemberId`)로 잡고 시작하므로 둘이 겹쳐도 한쪽이 다른 쪽의 결과를 덮어쓰지 않습니다.

이 벌크 쿼리가 **스트릭 하루 넘김의 정본**입니다. 규칙(어제 풀었으면 유지, 아니면 0/오늘, 오른쪽 시프트, 기준일 갱신)은 `RatingV3Repository` 의
javadoc 과 리포지토리 테스트가 보관합니다. 구 `rating`·`rating_v2` 는 지난 기록이라 더 이상 갱신하지 않습니다.

### 주기별 지표

적재 스케줄러가 돌 때 직전 주기를 한 줄로 남깁니다. 형식은 [LOGGING.md](LOGGING.md) "지표 로그" 절에 있습니다. `leftover` 가 연속으로 0보다
크면 한 주기가 주기 안에 끝나지 않는 것이므로 적재 주기를 늘리거나(회원 약 1,100명부터 30분) solved.ac 에 클라이언트 배수 상향을 요청합니다.

### 설정

`application-rating.yml` (`hiarc.rating.*`, `RatingRefreshProperties`). 테스트(`src/test/resources/application.yml`)는 적재를 끄고(`-`)
워커 틱을 1시간으로 둡니다. 큐 동작은 테스트가 큐·워커·갱신기를 직접 불러 확인합니다.

| 키 | 기본값 | 뜻 |
|---|---|---|
| `hiarc.rating.queue.enqueue-cron` | `0 0/15 * * * *` | 적재 주기 |
| `hiarc.rating.queue.worker-delay` | `200ms` | 워커 틱 간격 |
| `hiarc.rating.feed.page-size` | `100` | 피드 `limit`. 최대 500 |
| `hiarc.rating.feed.max-pages-per-member` | `20` | 회원 한 명이 한 번에 읽는 피드 페이지 상한 |
| `hiarc.rating.backfill-limit` | `7d` | 반영 하한의 "지금 - 7일" |

## 학기 롤오버 (SemesterRolloverScheduler)

`domain/semester/application/SemesterRolloverScheduler.java` (구 `MemberSchedulerService`는 M3에서 삭제):

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `rolloverSemester()` | cron `0 0 0 1 3,9 *` (3월 1일·9월 1일 자정 = 학기 경계) | 학기 상태 전환 + 이벤트 발행 |

흐름 (학기 전환은 `@Transactional`, 등급 재계산은 이벤트로 분리 — [EVENT.md](EVENT.md)):

1. **학기 상태 전환**: 현재 학기 `close()` → `SemesterClosedEvent` 발행 → 다음 학기가 없으면 `Semester.createNextSemester()`로 생성 → PREPARING이면 `start()` → `SemesterStartedEvent` 발행
2. **등급 재계산 (비동기)**: `member/application/handler/SemesterEventHandler`가 `SemesterStartedEvent`를 수신해
   전원 강등(공식 계정 제외 — `hiarc.official-account.solvedac-user-id` 의 solved.ac 계정 번호로 판정) 후 새 학기 `SemesterMemberV3` 기준으로 재승격 — 전량 재계산이라 재실행 멱등

즉, **회원의 현재 역할은 "현재 학기의 SemesterMemberV3 기록"에서 파생**됩니다. 구 경로의 예외 삼킴은 제거되어 실패 시 학기 전환 트랜잭션이 전체 롤백되고, 이벤트 처리 실패는 `EventRetryManager`가 재제출합니다. 수동 트리거는 `POST /admin/members/update-regular-to-associate`(URL 유지)로 가능하며 등급 반영은 수 초 지연될 수 있습니다.

## 이벤트 재시도 (EventRetryManager)

`global/modulith/EventRetryManager.java` — Modulith 이벤트 레지스트리의 미완료 발행을 재제출합니다:

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `retryIncompleteEvents()` | `fixedDelay` 5초 | 발행 후 10~30초 경과한 미완료 이벤트 재제출 |
| `logDeadLetterEvents()` | `fixedDelay` 60분 | 30초 초과 미완료 이벤트를 데드 레터로 간주해 warn 로깅 |

상세 의미론과 핸들러 멱등 규칙은 [EVENT.md](EVENT.md) 참조.

## 비동기 처리

지금 `@Async` 로 도는 코드는 `@ApplicationModuleListener` 이벤트 핸들러뿐입니다(애너테이션이 `@Async` 를 포함한다).
그래서 `AsyncConfig` 와 `@EnableAsync` 는 그대로 둡니다. 스터디 과제 자동 채점을 하던 `StudyAsyncService` 는 #192 에서
LinearSolve 스코어보드 연동과 함께 지웠습니다.

주의:

- `@Async` 메서드의 예외는 호출자에게 전파되지 않고 `GlobalAsyncExceptionHandler`가 로깅만 합니다 (`@ApplicationModuleListener` 핸들러의 실패는 이벤트 레지스트리에 미완료로 남아 재제출 대상)
- 풀이 작으므로(max 3, queue 10) 대량 비동기 작업 추가 시 `AsyncConfig` 조정 필요

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [EXTERNAL.md](EXTERNAL.md) - 레이팅 갱신 큐가 호출하는 solved.ac API v4 와 로컬 리미터
- [SECURITY.md](SECURITY.md) - 역할 체계 (롤오버가 재계산하는 대상)
- [EXCEPTION.md](EXCEPTION.md) - 비동기 예외 처리
- [EVENT.md](EVENT.md) - 도메인 이벤트·레지스트리·재시도 전략
