# LOGGING.md

이 문서는 HIARC-Platform-BE 의 **로깅 체계와 CloudWatch Logs 연동**을 설명합니다. (이슈 #134)

---

## 1. 로그 파이프라인

```
앱 코드  log.info(...)                        @Slf4j (전부 Lombok)
   │
   ▼
logback  src/main/resources/logback-spring.xml   프로필별 레벨, CONSOLE appender 하나
   │
   ▼
컨테이너 stdout (PID 1)                          파일로 쓰지 않는다
   │
   ▼
도커 데몬  awslogs 로그 드라이버                  인증 = EC2 인스턴스 역할
   │
   ▼
CloudWatch Logs (ap-northeast-2)
   ├── /hiarc/dev/server    스트림: dev-server-1
   └── /hiarc/prod/server   스트림: prod-server-1
```

**앱은 AWS 를 전혀 모른다.** 로깅 관련 AWS SDK 의존성도, 자격증명도, appender 라이브러리도 없다.
로그 전송이 막혀도 애플리케이션 스레드는 영향받지 않는다.

---

## 2. 프로필별 로그 레벨

`logback-spring.xml` 의 `<springProfile>` 세 블록이 전부다. appender 는 **CONSOLE 하나뿐**이다.

| 프로필 | 어디 | root | `com.hiarc.hiarc` | 기타 |
|---|---|---|---|---|
| `local` | 개발자 로컬·**테스트** | INFO | `${LOG_LEVEL_APP:-DEBUG}` | `org.hibernate.SQL=${LOG_LEVEL_SQL:-DEBUG}`, `org.springframework.web=${LOG_LEVEL_WEB:-INFO}` |
| `test` | dev 서버 | INFO | INFO | — |
| `prod` | 운영 서버 | INFO | INFO | — |

로컬에서 소음을 끄려면 환경변수로 덮어쓴다:

```bash
LOG_LEVEL_SQL=off ./gradlew bootRun
```

> 테스트는 `src/test/resources/application.yml` 이 `spring.profiles.active: local` 을 강제하므로
> **항상 `local` 블록을 탄다.**

### 하지 않는 것과 그 이유

| 하지 않는 것 | 이유 |
|---|---|
| 커스텀 `<pattern>` 정의 | Boot 기본 패턴의 ISO-8601 타임스탬프가 §5 multiline 정규식의 기준이다. 패턴을 바꾸면 CloudWatch 에서 스택트레이스가 여러 이벤트로 쪼개진다 |
| 파일 appender · 롤링 정책 | 컨테이너 stdout 이 유일한 출구다. 파일로 쓰면 awslogs 드라이버가 보지 못한다 |
| `AsyncAppender` | 이 트래픽 규모에서 얻는 게 없고 종료 시 로그 유실 위험만 는다 |
| JSON 구조화 로깅 | 이번 범위 밖. Boot 4 는 `logging.structured.format.console` 로 지원한다 (§8) |
| MDC / traceId | 이번 범위 밖 (§8) |

배포 프로필(`application-test.yml`·`application-prod.yml`)에는 `spring.output.ansi.enabled: never` 를 박아 뒀다.
컨테이너에 TTY 가 없어 기본값으로도 꺼지지만, compose 에 `tty: true` 가 켜지면 ANSI 이스케이프가 CloudWatch 에 그대로 들어간다.

---

## 3. 요청 로깅 — `[REQUEST]`

`global/logging/RequestLoggingFilter` 가 **모든 HTTP 요청을 INFO 한 줄**로 남긴다.

```
[REQUEST] GET /studies/1 200 (0.123s) query=page=0&size=10
[REQUEST] GET /studies/999999 404 (0.002s)
[REQUEST] POST /studies ERR (1.402s)
```

| 필드 | 설명 |
|---|---|
| 메서드 | `GET`·`POST`… |
| URI | 쿼리 문자열을 뺀 경로 |
| 상태 | 응답 상태 코드. 체인이 **예외로 빠져나가면 `ERR`** — 그 시점의 `response.getStatus()` 는 아직 200 일 수 있어 그대로 찍으면 거짓말이 된다 |
| 소요 시간 | `System.nanoTime()` 기준 초, 소수 3자리 |
| `query=` | 쿼리 문자열. 없으면 필드 자체를 붙이지 않는다 |

필터는 `@Order(Ordered.HIGHEST_PRECEDENCE)` 로 등록돼 **Security 필터 체인(order -100)보다 앞**에 선다.
그래서 401/403 으로 막힌 요청도 한 줄이 남는다. (실측: MockMvc 필터 배열에서 index 0, Security 는 index 4)

### 제외 경로

`global/logging/LoggingPaths.EXCLUDED_PREFIXES` — **접두사 매칭**이다.

```
/actuator      /swagger-ui      /v3/api-docs      /favicon.ico
```

헬스체크 폴링과 API 문서 조회는 트래픽 기록으로서의 가치가 없고 CloudWatch 비용만 밀어 올린다.
정확 일치 목록으로 관리하면 정적 자산이 늘 때마다 새는 구조라 접두사로 한다.

---

## 4. 로그 레벨 규율

| 상황 | 레벨 | 근거 |
|---|---|---|
| 정상 요청 한 줄 | INFO | 트래픽 기록 |
| 4xx — 검증 실패, 없는 리소스, **만료 토큰** | **INFO** | 정상 운영 이벤트다. 알람 대상이 아니다 |
| 인가 실패(403) · 이상 징후(JWT **서명 오류**) | **WARN** | 공격일 수 있어 눈에 띄어야 한다 |
| 5xx · 외부 연동 실패 · 배치 실패 | **ERROR** + throwable | 사람이 개입해야 한다 |

예외: solved.ac 요청 한도로 답하는 503(`SOLVEDAC_RATE_LIMITED`)은 기다리면 풀리는 일시 상태라 **WARN**, throwable 없이 남긴다
([EXCEPTION.md](./EXCEPTION.md) 핸들러 표, [EXTERNAL.md](./EXTERNAL.md) 7절).

**4xx 를 WARN 으로 두면 안 되는 이유**: 앞으로 만들 에러율 알람의 신호가 평상시 클라이언트 트래픽으로 미리 오염된다.
없는 스터디 조회 404 와 LinearSolve 연동 실패 502 가 같은 레벨이면 알람 임계치를 정할 수 없다.

### 코드에서 지킬 것

- **예외를 로깅할 때는 throwable 을 항상 마지막 인자로 넘긴다** — `log.error("...: {}", arg, e)`.
  `e.getMessage()` 만 찍으면 스택트레이스가 영영 남지 않는다.
- `e.getStackTrace()` 를 **포맷 인자로 넘기지 않는다.** 배열의 `toString()`(`[Ljava.lang.StackTraceElement;@…`)이
  메시지에 박히고 스택트레이스가 두 번 찍힌다.
- **예외 생성자에서 로깅하지 않는다.** 기록 여부와 레벨은 그 예외를 처리하는 쪽의 판단이다.
  생성 시점에 찍으면 잡아서 정상 흐름으로 되돌린 예외까지 로그에 남는다.

### PII·시크릿 금지 (절대 규칙)

**어떤 레벨에서도** 다음을 로그에 남기지 않는다:

- 이메일 주소 · 이메일 인증 코드
- JWT 원문 · 쿠키 값 · 비밀번호
- 외부 서비스 토큰 — solved.ac 액세스·리프레시 토큰, 클라이언트 시크릿
- **요청/응답 본문** — 그래서 `RequestLoggingFilter` 는 `ContentCachingRequestWrapper` 를 쓰지 않는다
- 엔티티·DTO 의 `toString()` — 그 안에 위 항목들이 들어 있다.
  `GlobalAsyncExceptionHandler` 가 파라미터 값 대신 **클래스명·메서드명·파라미터 개수**만 남기는 이유다

식별이 필요하면 `memberId` 같은 **불투명 ID** 를 쓴다. LinearSolve·solved.ac `handle` 은 공개 식별자라 허용한다.

> CloudWatch 에 평문으로 한 번 들어가면 **회수할 수 없다.** 보존 기간이 지나야 사라진다.

### 지표 로그

배치가 주기마다 남기는 지표는 `이름 키=값 키=값 ...` 한 줄로 쓴다. CloudWatch Logs Insights 에서 `parse` 로 바로 뽑을 수 있게
키는 camelCase, 값은 공백 없는 숫자나 짧은 영문 토큰(`reason=solvedac-auth`, 핸들)으로 둔다. 식별자가 필요하면 `memberId` 를 쓴다.
일부 줄은 `키=값` 뒤에 사람이 읽을 설명을 덧붙이므로 `parse` 패턴은 앞쪽 키만 잡는다.

| 이름 | 레벨 | 남기는 곳 | 예 |
|---|---|---|---|
| `rating-cycle` | INFO, `leftover>0` 이면 WARN | `RatingRefreshEnqueueScheduler` 가 다음 적재 직전에 직전 주기를 | `rating-cycle enqueued=312 skippedStale=2 processed=312 unchanged=221 feedPages=104 unitsUsed=416 leftover=0 rateLimited=0 failed=0 durationSec=262` |
| `rating-daily-reset` | INFO | `RatingBatchScheduler` 06:00 초기화 | `rating-daily-reset serviceDate=2026-12-13` |
| `rating-feed-truncated` | WARN | 회원 한 명의 피드가 페이지 상한에 닿았을 때 | `rating-feed-truncated memberId=1000123 pages=20` |
| `rating-handle-expired` | INFO | solved.ac 가 회원 핸들에 404 를 줬을 때. 회원 쪽 처리는 `MemberHandleExpiredEvent` 로 넘긴다 | `rating-handle-expired memberId=1000123 handle=example` |
| `rating-refresh-failed` | WARN(solved.ac 장애) · ERROR(자격 증명, 그 밖의 예외) | 회원 한 명 갱신 실패 | `rating-refresh-failed memberId=1000123 reason=solvedac-unavailable` |
| `rating-worker-stopped` | WARN | 자격 증명 거부로 워커가 이번 주기의 큐를 비웠을 때 | `rating-worker-stopped reason=solvedac-auth dropped=311` |

`rating-cycle` 의 키: `enqueued` 새로 넣은 회원, `skippedStale` 핸들을 다시 확인해야 해 뺀 회원, `processed` 끝낸 회원(건너뜀·핸들 만료 포함),
`unchanged` 푼 문제 수가 같아 피드를 읽지 않은 회원, `feedPages` 읽은 피드 페이지, `unitsUsed` 응답을 받은 solved.ac 요청, `leftover` 다음
적재 직전에 큐에 남은 회원, `rateLimited` 요청 한도로 되돌린 횟수, `failed` 실패한 회원, `durationSec` 주기 시작부터 마지막 회원을 끝낼 때까지.
solved.ac 장애의 원인은 클라이언트(`SolvedAcErrorHandler` 는 오류 응답, `SolvedAcFacade` 는 타임아웃·연결 실패)가 호출마다 남기므로 회원별 `rating-refresh-failed` 줄에는 스택트레이스를 붙이지 않는다.

---

## 5. CloudWatch 전송 — awslogs 도커 로그 드라이버

`docker-compose.{dev,prod}.yml` 의 `server` 서비스에만 붙는다. `redis` 는 기본 드라이버 그대로다.

```yaml
    logging:
      driver: awslogs
      options:
        awslogs-region: "ap-northeast-2"
        awslogs-group: "/hiarc/dev/server"      # prod 는 /hiarc/prod/server
        awslogs-multiline-pattern: '^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}\.\d{3}'
        tag: "{{.Name}}"
```

네 가지가 중요하다:

1. **로그 그룹 이름을 하드코딩한다.** `${SPRING_PROFILES_ACTIVE}` 로 유도하면 dev 서버는 프로필이 `test` 라
   `/hiarc/test/server` 라는 오해를 부르는 이름이 나온다.
2. **multiline 정규식은 반드시 작은따옴표로 감싼다.** YAML 큰따옴표 안에서 `\d` 는 유효한 이스케이프가 아니라
   파싱이 깨진다. 이 정규식이 있어야 자바 스택트레이스가 CloudWatch 에서 **한 이벤트로 묶인다**.
3. `tag: "{{.Name}}"` → 스트림 이름이 컨테이너명(`dev-server-1`)이 된다.
   미설정 시 기본값은 64자 컨테이너 ID 라 재배포마다 새 스트림이 생기고 식별이 불가능해진다.
4. **`awslogs-create-group` 을 켜지 않는다.** 자동 생성된 그룹은 보존 기간이 "무기한"이 되어 비용이 계속 는다.
   그룹은 보존 기간과 함께 사람이 먼저 만든다(§6).

---

## 6. AWS 사전 작업 체크리스트 (배포 **전에** 사람이 수행)

> ⚠️ **awslogs 드라이버는 로그 그룹이 없거나 IAM 권한이 없으면 컨테이너를 기동시키지 못한다.**
> 아래를 끝내기 전에 compose 변경을 배포하면 **서버가 뜨지 않는다.**

- [ ] **로그 그룹 2개 생성** (리전 `ap-northeast-2`): `/hiarc/dev/server`, `/hiarc/prod/server`
- [ ] **보존 기간 설정**: dev 30일, prod 90일 (미설정 = 무기한 보관 → 비용 증가)
- [ ] **EC2 인스턴스 역할에 정책 추가** — 새 역할을 만들지 않는다. S3 용으로 이미 붙어 있는 역할에 추가한다
      (`AwsConfig` 의 S3 클라이언트가 기본 credentials chain 을 쓰므로 인스턴스 역할은 이미 존재한다)

```json
{
  "Effect": "Allow",
  "Action": ["logs:CreateLogStream", "logs:PutLogEvents", "logs:DescribeLogStreams"],
  "Resource": [
    "arn:aws:logs:ap-northeast-2:<ACCOUNT_ID>:log-group:/hiarc/dev/server:*",
    "arn:aws:logs:ap-northeast-2:<ACCOUNT_ID>:log-group:/hiarc/prod/server:*"
  ]
}
```

`logs:CreateLogGroup` 은 필요 없다 (그룹을 미리 만들었으므로).
`<ACCOUNT_ID>` 는 실제 계정 ID 로 바꿔 넣되 **문서·코드·커밋에 적지 않는다.**

- [ ] **dev 에 먼저 배포**하고 §7 로 확인한 뒤에만 prod 로 넘어간다

---

## 7. 검증 명령

```bash
# EC2 에서 — 드라이버가 실제로 붙었는지
docker inspect -f '{{.HostConfig.LogConfig.Type}}' dev-server-1     # → awslogs

# 스트림이 생겼는지
aws logs describe-log-streams --log-group-name /hiarc/dev/server \
  --order-by LastEventTime --descending --max-items 3

# 로그가 들어오는지
aws logs tail /hiarc/dev/server --since 10m --follow

# 요청 한 줄이 남는지
aws logs filter-log-events --log-group-name /hiarc/dev/server \
  --filter-pattern '[REQUEST]' --max-items 10

# 헬스체크가 살아 있고 로그에는 남지 않는지
curl -s https://<dev-host>/actuator/health      # → {"status":"UP"}
```

확인할 것:

1. **스택트레이스가 한 이벤트로 묶이는지** — 여러 줄로 쪼개져 있으면 §5-2 의 따옴표 문제다.
2. **ANSI 이스케이프(`\x1b[`)가 없는지** — 있으면 `spring.output.ansi.enabled` 가 안 먹은 것이다.
3. **`/actuator/health` 호출이 `[REQUEST]` 로 남지 않는지** — 남으면 제외 경로가 안 먹은 것이다.
4. **인증 없이 부른 요청이 401 로 한 줄 남는지** — 안 남으면 필터가 Security 뒤에 선 것이다.

로컬 확인:

```bash
./gradlew bootRun            # local 프로필
curl -s localhost:8080/actuator/health
curl -s 'localhost:8080/semesters?page=0'
```

---

## 8. 롤백

compose 에서 `logging:` 블록을 지우고 다시 올리면 즉시 기본 드라이버로 돌아간다.

```bash
docker compose -f docker-compose.dev.yml -p dev up -d
```

> ⚠️ **awslogs 드라이버로 전환하면 `docker logs` 가 더 이상 동작하지 않는다** (awslogs 는 읽기를 지원하지 않는다).
> 그 시점부터 로그 조회 경로는 CloudWatch 뿐이다. **팀에 공지할 것.**

---

## 9. 이번 범위 밖 (후속 과제)

- **MDC / traceId** — 한 요청에서 나온 모든 로그를 한 키로 묶기. `@Async`·`@Scheduled` 스레드 전파에는 `TaskDecorator` 가 필요하다
- **JSON 구조화 로깅** — `logging.structured.format.console`. CloudWatch Logs Insights 필드 질의가 가능해진다
- **CloudWatch 메트릭 필터 · 알람** — ERROR 발생률·5xx 비율
- **도커 `json-file` 회전 설정** — `server` 는 awslogs 전환으로 무의미해지지만 `redis` 는 여전히 무제한이다
- **Micrometer / Prometheus 메트릭** — 이번에 넣은 Actuator 는 `health` 만 노출한다

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [INFRASTRUCTURE.md](./INFRASTRUCTURE.md) - 인프라 구성, 프로필/설정 파일 구조
- [EXCEPTION.md](./EXCEPTION.md) - 예외 처리 전략, API 응답 규격
- [DEPLOYMENT.md](./DEPLOYMENT.md) - CI/CD 파이프라인
- [EXTERNAL.md](./EXTERNAL.md) - 외부 연동 (LinearSolve 파트너 API, solved.ac API v4, AWS S3)
