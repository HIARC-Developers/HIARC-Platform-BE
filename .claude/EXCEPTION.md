# EXCEPTION.md

이 문서는 HIARC-Platform-BE 프로젝트의 예외 처리 전략과 API 응답 규격을 설명합니다.

관련 파일은 모두 `global/common/` 아래에 있습니다:

```
global/common/
├── apiPayload/
│   ├── ApiResponse.java                  # 공통 응답 엔벨로프
│   └── code/
│       ├── BaseCode.java                 # 성공 코드 인터페이스
│       ├── BaseErrorCode.java            # 에러 코드 인터페이스
│       ├── dto/ReasonDTO.java, ErrorReasonDTO.java
│       └── status/
│           ├── SuccessStatus.java        # 성공 코드 enum
│           └── ErrorStatus.java          # 에러 코드 enum (중앙 집중)
└── exception/
    ├── GeneralException.java             # 비즈니스 예외 (solved.ac 클라이언트 예외만 이를 상속)
    ├── GlobalExceptionHandler.java       # @RestControllerAdvice
    └── GlobalAsyncExceptionHandler.java  # @Async 예외 핸들러
```

---

## 예외 처리 전략

- 모든 비즈니스 예외는 **단일 예외 클래스** `GeneralException`으로 생성합니다. 도메인별 예외 클래스는 없습니다 (`domain/member/exception/`은 빈 디렉토리 유산).
- **예외는 solved.ac 클라이언트 하나입니다.** `global/solvedac/exception/`의 봉인된 `SolvedAcException`과 4종(`SolvedAcUserNotFoundException`, `SolvedAcRateLimitedException`, `SolvedAcAuthException`, `SolvedAcUnavailableException`)이 `GeneralException`을 상속합니다. 레이팅 큐 워커가 실패 종류마다 다르게 움직여야 하고 429 는 `retryAfter`를 실어 날라야 해서입니다. `GeneralException`이라 웹 요청에서는 아래 핸들러가 그대로 처리하고, 요청 한도(`SolvedAcRateLimitedException`)만 전용 핸들러가 `Retry-After` 헤더를 붙여 503 으로 답합니다 ([EXTERNAL.md](EXTERNAL.md) 7절). 다른 곳에 예외 클래스를 새로 만들지 마세요.
- 예외 종류는 `ErrorStatus` enum 값으로 구분합니다.

**사용 패턴** (서비스 계층 가드절):

```java
Study study = studyRepository.findById(studyId)
        .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
```

## GeneralException

`global/common/exception/GeneralException.java`:

```java
public class GeneralException extends RuntimeException {
    private final BaseErrorCode code;

    public GeneralException(BaseErrorCode code) {
        super(code.getReason().message());
        this.code = code;
    }
}
```

> **생성자에서 로깅하지 않습니다.** 기록 여부와 레벨은 예외를 처리하는 쪽(`GlobalExceptionHandler`)의 판단입니다.
> 생성 시점에 찍으면 잡아서 정상 흐름으로 되돌린 예외까지 남고, 핸들러까지 올라간 예외는 같은 사건이 두 번 기록됩니다.

## ErrorStatus

`global/common/apiPayload/code/status/ErrorStatus.java` — `BaseErrorCode` 구현 enum, 약 130개 항목이 도메인별로 그룹핑되어 있습니다.

```java
public enum ErrorStatus implements BaseErrorCode {
    // 기본 응답
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON500", "서버 에러"),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON400", "잘못된 요청입니다."),

    // 인증 관련
    EXPIRED_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4003", "만료된 액세스 토큰입니다."),

    // 학회원 관련
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER4001", "학회원이 존재하지 않습니다."),

    // 스터디 관련
    STUDY_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4001", "존재하지 않는 스터디입니다"),
    ...
}
```

네이밍/코드 규칙:

- enum 이름: `도메인_원인` (예: `STUDY_NOT_FOUND`, `STUDENTID_CONFLICT`)
- 문자열 코드: `도메인접두사 + HTTP상태 + 일련번호` (예: `STUDY4001`, `AUTH4003`, `RATING4008`)
- 시그니처: `NAME(HttpStatus, "CODE", "한국어 메시지")`
- 새 에러 코드는 해당 도메인 그룹 주석 아래에 추가

## ApiResponse

`global/common/apiPayload/ApiResponse.java` — 공통 응답 엔벨로프:

```json
{ "code": "STUDY4001", "message": "존재하지 않는 스터디입니다", "success": false }
```

- **직렬화되는 키는 `success` 다** (`isSuccess` 가 아니다). 필드명이 `isSuccess` 이고 Lombok `@Getter` 가
  `isSuccess()` 를 만들면서 Jackson 이 프로퍼티명을 `success` 로 유도한다 — Jackson 2·3 모두 동일하다.
  따라서 클래스에 붙은 `@JsonPropertyOrder({"isSuccess", ...})` 는 존재하지 않는 프로퍼티를 가리켜
  **아무 효과가 없다**. 키 순서를 보장하지 않으므로 클라이언트는 순서에 의존하면 안 된다.
- `data`는 null이면 생략(`@JsonInclude(NON_NULL)`)
- 정적 빌더: `of(BaseCode, result)` (성공), `onSuccess()` (본문 없는 성공), `of(BaseErrorCode, result)` (실패), `ofValidationError(s)` (검증 메시지를 message 필드에 결합)

> **주의**: 성공 응답은 컨트롤러에 따라 `ApiResponse` 엔벨로프 없이 DTO를 직접 반환하는 경우가 많습니다. **오류 응답만은 항상** `ApiResponse` 형식입니다 (GlobalExceptionHandler와 Security 핸들러가 보장).

## GlobalExceptionHandler

`global/common/exception/GlobalExceptionHandler.java` — `@RestControllerAdvice`. 요청 정보(`[METHOD] URI`)와 함께 로깅 후 `ApiResponse`로 응답합니다.

| 예외 | 처리 | 로그 레벨 |
|------|------|------|
| `GeneralException` | 해당 `ErrorStatus`의 HttpStatus로 응답 | **HttpStatus로 분기** — 5xx는 `error` + throwable, 4xx는 `info` |
| `SolvedAcRateLimitedException` | 503 `SOLVEDAC_RATE_LIMITED` + `Retry-After`(초, 올림, 최소 1) | `warn` — 기다리면 풀리는 일시 상태라 5xx 이지만 `error` 가 아니다 |
| `MethodArgumentNotValidException` | 필드 오류 메시지들을 모아 400 + `ofValidationErrors` | `info` |
| `ConstraintViolationException` | 위와 동일 (`@Validated` 파라미터 검증) | `info` |
| `HttpRequestMethodNotSupportedException` | 400 + 지원 메서드 안내 | `info` |
| `MissingRequestCookieException` | 400 + 누락 쿠키명 안내 | `info` |
| `AccessDeniedException` | **인증됨 → 403 `FORBIDDEN` / 익명 → 401** (필터가 기록한 사유, 기본 `JWT_TOKEN_MISSING`) | 403은 **`warn`** — 인가 실패는 공격일 수 있어 눈에 띄어야 합니다. 401은 `info` — 미인증은 정상 클라이언트 이벤트 |
| `RuntimeException` (catch-all) | 500 `INTERNAL_SERVER_ERROR` | `error` + throwable |

4xx가 `info`인 이유: 검증 실패·없는 리소스·만료 토큰은 정상 운영 이벤트입니다. `warn`으로 두면 앞으로 만들
에러율 알람의 신호가 평상시 클라이언트 트래픽으로 미리 오염됩니다. 레벨 규율 전체는 [LOGGING.md](LOGGING.md) §4를 보세요.

> 예외를 로깅할 때는 **throwable을 항상 마지막 인자로** 넘깁니다 (`log.error("...: {}", arg, e)`).
> `e.getStackTrace()`를 포맷 인자로 넘기면 배열의 `toString()`이 메시지에 박히고 스택트레이스가 두 번 찍힙니다.

Security 필터 체인에서 발생하는 인증/인가 실패는 `@RestControllerAdvice`에 도달하지 않으므로, `WebSecurityConfig`에 동일한 `ApiResponse` 형식의 `JsonAccessDeniedHandler`(403 `FORBIDDEN`)와 `JsonAuthenticationEntryPoint`(401)가 등록되어 있습니다 (`global/security/handler/`). EntryPoint는 `JwtAuthenticationFilter`가 request attribute에 기록한 토큰 실패 사유(`JwtAuthenticationFailure`)를 읽어 만료(`AUTH4003`)·형식 오류(`AUTH4005`)·서명 오류(`AUTH4007`) 등으로 세분화하고, 기록이 없으면 토큰 누락(`AUTH4008`)으로 응답합니다. 필터 로그는 만료·형식 오류·미지원 토큰이 `info`, **서명 오류(`SignatureException`)만 `warn`** 입니다 — 서명 불일치는 위조 시도일 수 있습니다.

### 401/403 규율

- **401 = 인증 실패** (토큰 누락·만료·무효), **403 = 인가 실패** (인증된 사용자의 권한 부족). 메시지가 "권한이 없습니다"인 코드를 미인증 분기에 쓰지 않습니다.
- 서비스 계층에서 현재 사용자가 필요하면 `MemberUtil.getCurrentMemberIdOrThrow()` / `getCurrentMemberOrThrow()`를 사용합니다 — 미인증이면 401(필터 기록 사유로 세분화), 인증됐지만 회원 행이 없으면(탈퇴자 stale 토큰) 404 `MEMBER_NOT_FOUND`. 익명 허용 경로에서 분기가 필요할 때만 `Optional` 반환형(`getCurrentMember()`)을 씁니다.
- 코드 없이 즉석 401이 필요하면 `throw JwtAuthenticationFailure.unauthorized()`.
- 중복이던 `ACCESS_DENIED`(COMMON4009)·`INVALID_JWT_TOKEN`(COMMON4012)·`JWT_TOKEN_MISSING_FROM_COOKIE`(COMMON4013)는 #183에서 삭제됐습니다 — 403은 `FORBIDDEN`(COMMON403), 401은 `AUTH` 그룹 코드만 씁니다.

## GlobalAsyncExceptionHandler

`@Async` 메서드에서 던져진 예외는 호출자에게 전파되지 않으므로, `AsyncUncaughtExceptionHandler` 구현체가 로깅만 수행합니다 (`global/config/AsyncConfig.java`에서 등록). `@Scheduled` 메서드는 자체적으로 try-catch 하거나 예외 발생 시 다음 주기에 재시도되는 구조에 의존합니다.

> **파라미터 값을 찍지 않습니다.** 비동기 메서드의 인자는 엔티티·DTO인 경우가 많고 그 `toString()` 안에는 이메일 주소 같은
> PII가 들어 있습니다. 선언 클래스명·메서드명·**파라미터 개수**만 남기고 원인 추적은 throwable에 맡깁니다.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [DOMAIN.md](DOMAIN.md) - 계층별 검증 전략
- [SECURITY.md](SECURITY.md) - Security 필터 레벨의 예외 응답
