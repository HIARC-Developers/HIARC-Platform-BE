# SCHEDULER.md

이 문서는 HIARC-Platform-BE 프로젝트의 스케줄링/배치 작업과 비동기 처리를 설명합니다.

## 설정

- `global/config/SchedulingConfig.java` — `@EnableScheduling`, `ThreadPoolTaskScheduler` 풀 크기 5, 스레드 접두사 `Scheduled-`
- `global/config/AsyncConfig.java` — `@EnableAsync`, `ThreadPoolTaskExecutor` core 1 / max 3 / queue 10, 접두사 `Async-`, 미처리 예외는 `GlobalAsyncExceptionHandler`가 로깅. `app.async.enabled=false`로 통째로 비활성화 가능(통합 테스트가 SyncTaskExecutor로 치환할 때 사용 — [TESTING.md](TESTING.md))
- 서버 타임존은 `HiarcApplication`에서 `Asia/Seoul`로 고정 → cron 표현식은 KST 기준

---

## 레이팅 갱신 (RatingBatchScheduler)

`domain/rating/application/RatingBatchScheduler.java` — LinearSolve 파트너 API에서 **기간 증분**을 당겨와 학회원 레이팅을 갱신합니다. 배치 API가 한 번에 200명을 처리하므로 큐가 필요 없습니다.

> **#196 부터 스케줄이 걸려 있지 않습니다.** 회원 신원이 `member_v3` 로 옮겨 가면서 구 `rating_v2` 는 지난 기록 표시용 읽기 전용이 되었고,
> 15분 갱신과 06:00 초기화 둘 다 `@Scheduled` 를 뗐습니다. 클래스와 아래 설명은 solved.ac 기반 레이팅으로 바꾸는 #197 이 지울 때까지
> 남겨 둡니다. 다시 `@Scheduled` 를 붙이지 마세요 — `RatingBatchSchedulerTest` 가 리플렉션으로 막습니다.

```
[예전 15분마다]  refreshRatings()
            ├─ refreshTiers()   GET /users?handles=      (핸들 200명씩 분할)
            │                   → RatingV2.tier 갱신 (division 은 시즌 중 동결 — 아래)
            └─ refreshScores()  POST /users/solved-stats (커서가 같은 회원끼리 그룹)
                                → Σ tierRating × solved 를 점수로 반영, 커서 전진
```

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `refreshRatings()` | 없음 (예전 cron `0 0/15 * * * *`) | 배치 단일 진입점. 티어 → 점수 순서로 호출 |
| `refreshTiers()` | (위에서 호출) | 티어 배치 조회 후 `RatingV2ScoreService.updateTier` |
| `refreshScores()` | (위에서 호출) | 커서 그룹별 구간 조회 후 `RatingV2ScoreService.applySolvedStats` |
| `resetDailyStatus()` | 없음 (예전 cron `0 0 6 * * *`) | 일일 점수·스트릭 초기화 — JPQL 벌크 연산 (`RatingV2Repository.resetAllDailyScoreAndStreak`) |

### 디비전 동결 (시즌 중)

티어는 언제든 갱신되지만 **`RatingV2.division`은 시즌 중에는 바뀌지 않습니다.** `RatingV2ScoreService.updateTier`가 시즌 진행 중이면 디비전을 시즌 스냅샷(`SeasonScoreV2.division`)에 동결하고, 시즌이 끝나면 다음 틱부터 티어 기준(`Tier.toDivision()`)으로 따라잡습니다.

시즌 스냅샷 확정은 **티어 갱신 경로에서만** 합니다 — 방금 관측한 티어라 믿을 수 있기 때문입니다. 점수 반영 경로는 티어 배치가 실패한 틱에 낡은 티어를 들고 있을 수 있어, 거기서 확정하면 잘못된 디비전이 영구히 굳습니다. 확정 전(디비전 `null`) 구간은 다음 성공 티어 틱까지 디비전 랭킹에서 잠시 빠집니다. 한 번 확정된 스냅샷은 `SeasonScoreV2.updateDivision`이 엔티티 수준에서 덮어쓰기를 막습니다.

### 왜 큐를 없앴나

구 구조는 30분마다 전원을 `LinkedBlockingQueue`(용량 1200) 2개에 다시 적재하고 5초에 1건씩 소비했습니다. 30분당 약 360건이라 **승인 회원이 약 360명을 넘으면 큐가 단조 증가하다 캡에서 조용히 누락**되는 구조였습니다. 배치 API는 200명을 한 호출로 처리하므로 스로틀링 자체가 불필요합니다.

### 회원별 커서 (`RatingV2.statsCursorAt`)

"어디까지 집계했는가"를 회원마다 기록합니다. 구 구조의 생애 1회 초기화 래치(`isSolvedUpdatable`/`isTierUpdatable`)를 대체합니다 — 래치는 한 번 켜지면 영구히 켜져 있어 **한 학기 쉬었다 돌아온 회원의 비활동 기간 전량이 복귀 첫 틱에 점수로 들어갔습니다**.

구간 계산은 `application/support/RatingCursorWindow`:

```
to   = now
from = max( 커서 ?? 학기시작,  학기시작,  to - 7일 )
```

- 커서가 학기 시작보다 이르면 **학기 시작으로 클램프**합니다. 학회원이 아니던 기간의 풀이는 점수 대상이 아닙니다.
- 명세상 한 구간은 최대 1일이라, 밀린 커서는 1일 단위로 나눠 순차 호출합니다. 소급 상한은 **7일**이고 초과분은 버립니다.
- 정상 상태에서는 전원 커서가 같아 **그룹 1개 = 호출 1회**입니다. 신규 가입자(커서 `null`)와 복귀 회원만 별도 그룹이 됩니다.

### 커서를 전진시키지 않는 경우

명세가 "재조회해도 값이 불변"임을 보장하므로 재시도가 안전합니다. 다음 경우 커서를 그대로 둬 다음 틱에 다시 시도합니다.

| 상황 | 범위 |
|---|---|
| `fetchSolvedStats` 호출 실패 | 그 그룹 전원 |
| 응답 `missing_handles`에 포함 | 그 회원만 |
| 반영 중 예외 | 그 회원만 |

한 번 빠진 회원은 **그 그룹의 남은 구간에서도 제외**합니다. 1일차에 빠진 회원을 2일차에 반영하면 커서가 2일차 끝으로 전진해 1일차가 영구히 건너뛰어지기 때문입니다.

### 트랜잭션 경계

스케줄 메서드는 `@Transactional`이 **아닙니다**. 외부 호출이 트랜잭션 안에 있으면 네트워크 지연만큼 DB 커넥션을 붙잡습니다. 반영은 `RatingV2ScoreService`의 메서드 단위 트랜잭션에서 일어나며, 그래서 한 회원의 실패가 나머지를 말아먹지 않습니다.

### `resetDailyStatus`는 #196 까지 존치

#196 에서 스케줄을 뗐습니다(위 안내). 아래는 그 전까지의 설명입니다. 06:00 크론은 외부 API와 무관하게 `dailyScore`와 `Streak` 4개 컬럼만 SET하는 순수 내부 작업입니다. 제거 대상이었던 것은 티어·문제 수 큐 2종뿐입니다.

대상은 `rating_v2`입니다. 구 `rating` 테이블은 아카이브라 더 이상 갱신하지 않습니다.

이 벌크 쿼리가 **스트릭 하루 넘김의 정본**입니다. 같은 로직이 `Streak.advanceOneDay()`에도 한 벌 있었으나 호출자가 없어 삭제했습니다 — 규칙(어제 풀었으면 유지, 아니면 0/오늘, 오른쪽 시프트, 기준일 갱신)은 `RatingV2Repository`의 javadoc과 리포지토리 테스트가 보관합니다.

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

- [EXTERNAL.md](EXTERNAL.md) - 레이팅 배치가 호출하는 LinearSolve 파트너 API 연동
- [SECURITY.md](SECURITY.md) - 역할 체계 (롤오버가 재계산하는 대상)
- [EXCEPTION.md](EXCEPTION.md) - 비동기 예외 처리
- [EVENT.md](EVENT.md) - 도메인 이벤트·레지스트리·재시도 전략
