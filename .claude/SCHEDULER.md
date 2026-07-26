# SCHEDULER.md

이 문서는 HIARC-Platform-BE 프로젝트의 스케줄링/배치 작업과 비동기 처리를 설명합니다.

## 설정

- `global/config/SchedulingConfig.java` — `@EnableScheduling`, `ThreadPoolTaskScheduler` 풀 크기 5, 스레드 접두사 `Scheduled-`
- `global/config/AsyncConfig.java` — `@EnableAsync`, `ThreadPoolTaskExecutor` core 1 / max 3 / queue 10, 접두사 `Async-`, 미처리 예외는 `GlobalAsyncExceptionHandler`가 로깅. `app.async.enabled=false`로 통째로 비활성화 가능(통합 테스트가 SyncTaskExecutor로 치환할 때 사용 — [TESTING.md](TESTING.md))
- 서버 타임존은 `HiarcApplication`에서 `Asia/Seoul`로 고정 → cron 표현식은 KST 기준

---

## 레이팅 갱신 (RatingSchedulerService)

`domain/rating/application/RatingSchedulerService.java` — solved.ac 데이터를 주기적으로 당겨와 학회원 레이팅을 갱신합니다. **인메모리 큐 + 폴링** 구조로 API 호출 속도를 제한합니다.

```
[30분마다]  fillProblemUpdateQueue / fillTierUpdateQueue
            현재 학기 승인(APPROVED)된 REGULAR/ADMIN 회원의 bojHandle을 큐에 적재
                     ↓
[5초마다]   processProblemUpdateQueue / processTierUpdateQueue
            큐에서 핸들 1개 poll → SolvedAcService(Lambda) 호출 → RatingScoreService로 갱신
```

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `fillProblemUpdateQueue()` | cron `0 0/30 * * * *` | 문제 수 갱신 대상 적재 |
| `fillTierUpdateQueue()` | cron `0 0/30 * * * *` | 티어 갱신 대상 적재 |
| `processProblemUpdateQueue()` | `fixedRate = 5000` | 핸들 1개 처리 (5초당 1건 스로틀) |
| `processTierUpdateQueue()` | `fixedRate = 5000` | 핸들 1개 처리 |
| `resetDailyStatus()` | cron `0 0 6 * * *` | 일일 점수·스트릭 초기화 — JPQL 벌크 연산 (`RatingRepository.resetAllDailyScoreAndStreak`) |

- 큐: `domain/rating/application/support/RatingUpdateWaitingQueue.java` — `LinkedBlockingQueue<String>` 2개, 용량 각 1200. 포화 시 `offer`가 false를 반환하고 error 로그를 남깁니다 (해당 회원은 그 주기에 갱신 누락). 인메모리 유지 결정 근거(D4)는 클래스 javadoc과 [EVENT.md](EVENT.md) 참조.
- 큐는 인메모리이므로 서버 재시작 시 비워집니다. 다음 30분 주기에 다시 채워지므로 데이터 유실은 없습니다.

## 학기 롤오버 (SemesterRolloverScheduler)

`domain/semester/application/SemesterRolloverScheduler.java` (구 `MemberSchedulerService`는 M3에서 삭제):

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `rolloverSemester()` | cron `0 0 0 1 3,9 *` (3월 1일·9월 1일 자정 = 학기 경계) | 학기 상태 전환 + 이벤트 발행 |

흐름 (학기 전환은 `@Transactional`, 등급 재계산은 이벤트로 분리 — [EVENT.md](EVENT.md)):

1. **학기 상태 전환**: 현재 학기 `close()` → `SemesterClosedEvent` 발행 → 다음 학기가 없으면 `Semester.createNextSemester()`로 생성 → PREPARING이면 `start()` → `SemesterStartedEvent` 발행
2. **등급 재계산 (비동기)**: `member/application/handler/SemesterEventHandler`가 `SemesterStartedEvent`를 수신해
   전원 강등(공식 계정 `hiarc.official@gmail.com` 제외) 후 새 학기 `SemesterMember` 기준으로 재승격 — 전량 재계산이라 재실행 멱등

즉, **회원의 현재 역할은 "현재 학기의 SemesterMember 기록"에서 파생**됩니다. 구 경로의 예외 삼킴은 제거되어 실패 시 학기 전환 트랜잭션이 전체 롤백되고, 이벤트 처리 실패는 `EventRetryManager`가 재제출합니다. 수동 트리거는 `POST /admin/members/update-regular-to-associate`(URL 유지)로 가능하며 등급 반영은 수 초 지연될 수 있습니다.

## 이벤트 재시도 (EventRetryManager)

`global/modulith/EventRetryManager.java` — Modulith 이벤트 레지스트리의 미완료 발행을 재제출합니다:

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `retryIncompleteEvents()` | `fixedDelay` 5초 | 발행 후 10~30초 경과한 미완료 이벤트 재제출 |
| `logDeadLetterEvents()` | `fixedDelay` 60분 | 30초 초과 미완료 이벤트를 데드 레터로 간주해 warn 로깅 |

상세 의미론과 핸들러 멱등 규칙은 [EVENT.md](EVENT.md) 참조.

## 비동기 처리 (StudyAsyncService)

`domain/study/application/StudyAsyncService.java` — `@Async`로 BOJ 그룹 스코어보드 스크래핑(Lambda 호출, [EXTERNAL.md](EXTERNAL.md))을 요청 스레드 밖에서 수행합니다. 프로젝트에서 `@Async` 사용처는 이곳뿐입니다.

주의:

- `@Async` 메서드의 예외는 호출자에게 전파되지 않고 `GlobalAsyncExceptionHandler`가 로깅만 합니다 (`@ApplicationModuleListener` 핸들러의 실패는 이벤트 레지스트리에 미완료로 남아 재제출 대상)
- 풀이 작으므로(max 3, queue 10) 대량 비동기 작업 추가 시 `AsyncConfig` 조정 필요

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [EXTERNAL.md](EXTERNAL.md) - 스케줄러가 호출하는 Lambda/solved.ac 연동
- [SECURITY.md](SECURITY.md) - 역할 체계 (롤오버가 재계산하는 대상)
- [EXCEPTION.md](EXCEPTION.md) - 비동기 예외 처리
- [EVENT.md](EVENT.md) - 도메인 이벤트·레지스트리·재시도 전략
