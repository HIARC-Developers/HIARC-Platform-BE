# SCHEDULER.md

이 문서는 HIARC-Platform-BE 프로젝트의 스케줄링/배치 작업과 비동기 처리를 설명합니다.

## 설정

- `global/config/SchedulingConfig.java` — `@EnableScheduling`, `ThreadPoolTaskScheduler` 풀 크기 5, 스레드 접두사 `Scheduled-`
- `global/config/AsyncConfig.java` — `@EnableAsync`, `ThreadPoolTaskExecutor` core 1 / max 3 / queue 10, 접두사 `Async-`, 미처리 예외는 `GlobalAsyncExceptionHandler`가 로깅
- 서버 타임존은 `HiarcApplication`에서 `Asia/Seoul`로 고정 → cron 표현식은 KST 기준

---

## 레이팅 갱신 (RatingSchedulerService)

`domain/rating/application/RatingSchedulerService.java` — solved.ac 데이터를 주기적으로 당겨와 학회원 레이팅을 갱신합니다. **인메모리 큐 + 폴링** 구조로 API 호출 속도를 제한합니다.

```
[30분마다]  fillProblemUpdateQueue / fillTierUpdateQueue
            현재 학기 승인(APPROVED)된 REGULAR/ADMIN 회원의 bojHandle을 큐에 적재
                     ↓
[5초마다]   processProblemUpdateQueue / processTierUpdateQueue
            큐에서 핸들 1개 poll → SolvedAcService(Lambda) 호출 → RatingUtil로 갱신
```

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `fillProblemUpdateQueue()` | cron `0 0/30 * * * *` | 문제 수 갱신 대상 적재 |
| `fillTierUpdateQueue()` | cron `0 0/30 * * * *` | 티어 갱신 대상 적재 |
| `processProblemUpdateQueue()` | `fixedRate = 5000` | 핸들 1개 처리 (5초당 1건 스로틀) |
| `processTierUpdateQueue()` | `fixedRate = 5000` | 핸들 1개 처리 |
| `resetDailyStatus()` | cron `0 0 6 * * *` | 일일 점수·스트릭 초기화 — JPQL 벌크 연산 (`RatingRepository.resetAllDailyScoreAndStreak`) |

- 큐: `domain/rating/RatingUpdateWaitingQueue.java` — `LinkedBlockingQueue<String>` 2개, 용량 각 1200. 포화 시 `offer`가 false를 반환하고 경고 로그만 남깁니다 (해당 회원은 그 주기에 갱신 누락).
- 큐는 인메모리이므로 서버 재시작 시 비워집니다. 다음 30분 주기에 다시 채워지므로 데이터 유실은 없습니다.

## 학기 롤오버 (MemberSchedulerService)

`domain/member/application/MemberSchedulerService.java`:

| 메서드 | 트리거 | 동작 |
|--------|--------|------|
| `updateRegularMembersToAssociate()` | cron `0 0 0 1 3,9 *` (3월 1일·9월 1일 자정 = 학기 경계) | 학기 전환 + 회원 역할 재계산 |

전체 흐름 (단일 `@Transactional`):

1. **학기 상태 전환**: 현재 학기 `close()` → 다음 학기가 없으면 `Semester.createNextSemester()`로 생성 → `start()` (IN_PROGRESS)
2. **전원 강등**: 모든 REGULAR/ADMIN 회원을 `ASSOCIATE` + `AdminRole.NONE`으로 (예외: `hiarc.official@gmail.com`)
3. **운영진 재승격**: 새 학기 `SemesterMember` 중 `AdminRole != NONE`인 기록의 회원을 `ADMIN` + 해당 `AdminRole`로
4. **학회원 재승격**: 새 학기 `SemesterMember` 중 `ApplicationStatus.APPROVED`인 회원을 `REGULAR`로, 나머지는 `ASSOCIATE` 유지

즉, **회원의 현재 역할은 "현재 학기의 SemesterMember 기록"에서 파생**됩니다. 역할 관련 수정 시 이 스케줄러와의 정합성을 반드시 확인하세요.

## 비동기 처리 (StudyAsyncService)

`domain/study/application/StudyAsyncService.java` — `@Async`로 BOJ 그룹 스코어보드 스크래핑(Lambda 호출, [EXTERNAL.md](EXTERNAL.md))을 요청 스레드 밖에서 수행합니다. 프로젝트에서 `@Async` 사용처는 이곳뿐입니다.

주의:

- `@Async` 메서드의 예외는 호출자에게 전파되지 않고 `GlobalAsyncExceptionHandler`가 로깅만 합니다
- 풀이 작으므로(max 3, queue 10) 대량 비동기 작업 추가 시 `AsyncConfig` 조정 필요

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [EXTERNAL.md](EXTERNAL.md) - 스케줄러가 호출하는 Lambda/solved.ac 연동
- [SECURITY.md](SECURITY.md) - 역할 체계 (롤오버가 재계산하는 대상)
- [EXCEPTION.md](EXCEPTION.md) - 비동기 예외 처리
