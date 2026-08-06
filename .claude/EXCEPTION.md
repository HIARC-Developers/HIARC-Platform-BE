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
    ├── GeneralException.java             # 유일한 커스텀 예외
    ├── GlobalExceptionHandler.java       # @RestControllerAdvice
    └── GlobalAsyncExceptionHandler.java  # @Async 예외 핸들러
```

---

## 예외 처리 전략

- 모든 비즈니스 예외는 **단일 예외 클래스** `GeneralException`으로 생성합니다. 도메인별 예외 클래스는 없습니다 (`domain/member/exception/`은 빈 디렉토리 유산).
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
        log.warn("GeneralException 생성: code={}, message={}", ...);  // 생성 시점에 로깅
    }
}
```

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

| 예외 | 처리 |
|------|------|
| `GeneralException` | 해당 `ErrorStatus`의 HttpStatus로 응답 |
| `MethodArgumentNotValidException` | 필드 오류 메시지들을 모아 400 + `ofValidationErrors` |
| `ConstraintViolationException` | 위와 동일 (`@Validated` 파라미터 검증) |
| `HttpRequestMethodNotSupportedException` | 400 + 지원 메서드 안내 |
| `MissingRequestCookieException` | 400 + 누락 쿠키명 안내 |
| `AccessDeniedException` | 403 `FORBIDDEN` |
| `RuntimeException` (catch-all) | 500 `INTERNAL_SERVER_ERROR`, `log.error`로 스택트레이스 기록 |

Security 필터 체인에서 발생하는 인증/인가 실패는 `@RestControllerAdvice`에 도달하지 않으므로, `WebSecurityConfig`에 동일한 `ApiResponse` 형식의 `AccessDeniedHandler`(403 FORBIDDEN)와 `AuthenticationEntryPoint`(401 JWT_TOKEN_MISSING)가 별도로 등록되어 있습니다. JWT 파싱 예외는 `global/security/jwt/JwtExceptionFilter.java`가 처리합니다.

## GlobalAsyncExceptionHandler

`@Async` 메서드에서 던져진 예외는 호출자에게 전파되지 않으므로, `AsyncUncaughtExceptionHandler` 구현체가 로깅만 수행합니다 (`global/config/AsyncConfig.java`에서 등록). `@Scheduled` 메서드는 자체적으로 try-catch 하거나 예외 발생 시 다음 주기에 재시도되는 구조에 의존합니다.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [DOMAIN.md](DOMAIN.md) - 계층별 검증 전략
- [SECURITY.md](SECURITY.md) - Security 필터 레벨의 예외 응답
