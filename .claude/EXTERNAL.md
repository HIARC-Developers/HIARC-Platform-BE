# EXTERNAL.md

이 문서는 HIARC-Platform-BE 프로젝트의 외부 서비스 연동을 설명합니다.

## 개요

외부 통신은 크게 세 갈래입니다:

1. **AWS Lambda 경유** — BOJ 스크래핑과 solved.ac 통계 조회는 별도 Lambda 함수에 위임하고, 이 서버는 AWS SDK로 Lambda를 호출만 합니다
2. **OIDC (LinearSolve)** — 로그인. Spring Security OAuth2 Client가 discovery로 endpoint를 해결합니다 ([SECURITY.md](SECURITY.md))
3. **SMTP** — 홍익대 이메일 인증 코드 발송 (`spring-boot-starter-mail`)

solved.ac를 `RestTemplate`으로 직접 호출하던 소속 확인은 **제거됐습니다** (아래 3절). Feign/WebClient는 사용하지 않으며, Discord 연동은 없습니다.

```
global/
├── aws/       LambdaService, S3Service
├── solvedac/  SolvedAcService, dto/
├── boj/       BojService
├── mail/      MailSender, JavaMailSenderAdapter, EmailVerificationMailFactory
├── config/    AwsConfig
└── properties/ S3Properties, LambdaProperties, MailProperties, EmailVerificationProperties
```

---

## 1. AWS 공통 설정

`global/config/AwsConfig.java` — `LambdaClient`, `S3Client`, `S3Presigner` 빈 등록. 리전 `AP_NORTHEAST_2`, 자격 증명은 기본 credentials chain (코드에 정적 키 없음).

프로퍼티 (`application-aws.yml`, 프로필 `aws`는 항상 include):

```yaml
aws:
  s3:
    bucket: ${S3_BUCKET_NAME:}
  lambda:
    functions:
      scraper: ${LAMBDA_SCRAPER_NAME:}
      solved-tier: ${LAMBDA_SOLVED_TIER_NAME:}
      solved-problem-stats: ${LAMBDA_SOLVED_PROBLEM_STATS_NAME:}
```

## 2. Lambda 호출 (LambdaService)

`global/aws/LambdaService.java`:

```java
public JsonNode invokeLambda(String functionName, String payloadJson) {
    // InvocationType.REQUEST_RESPONSE로 동기 호출
    // 응답의 errorMessage 필드 존재 → RuntimeException
    // statusCode != 200 → RuntimeException
    // body 필드를 JsonNode로 파싱해 반환
}
```

Lambda 함수 응답 규격: `{ "statusCode": 200, "body": "<JSON string>" }` (API Gateway 프록시 형식).

## 3. solved.ac 연동 (SolvedAcService)

`global/solvedac/SolvedAcService.java`:

| 메서드 | 방식 | 용도 |
|--------|------|------|
| `fetchProblemStats(handle)` | Lambda `solved-problem-stats` 호출 | 푼 문제 통계 → `SolvedProblemDto` |
| `fetchTier(handle)` | Lambda `solved-tier` 호출 | 티어 → `TierDto` |

두 메서드 모두 Lambda 위임이라 이 서버가 solved.ac를 직접 호출하는 경로는 이제 없습니다. 레이팅 스케줄러가 주기 호출합니다 ([SCHEDULER.md](SCHEDULER.md)).

> **제거된 기능**: `validateHandle(handle)` — `https://solved.ac/api/v3/user/organizations`를 직접 호출해 BOJ 핸들이 "홍익대학교" 조직 소속인지 검증하던 메서드입니다. LinearSolve는 학교 소속 인증을 지원하지 않으므로, **소속 검증 축이 홍익대 이메일 인증으로 옮겨졌습니다** ([SECURITY.md](SECURITY.md)). 관련 에러 코드 `BOJ4001~4003`도 함께 제거됐습니다.

## 3-1. SMTP 메일 발송 (MailSender)

홍익대 이메일 인증 코드 발송에만 사용합니다.

| 구성요소 | 역할 |
|---|---|
| `MailSender` | 발송 경계 인터페이스. 통합 테스트는 `IntegrationTestSupport`에서 `@MockitoBean`으로 대체 |
| `JavaMailSenderAdapter` | 스프링 `JavaMailSender` 구현. 실패를 `EMAIL_SEND_FAILED`로 감쌈 |
| `EmailVerificationMailFactory` | 제목·본문 생성 (텍스트 블록 — 템플릿 엔진 미도입) |

- 설정은 `application-mail.yml`(프로필 `mail`, 항상 include). SMTP connection/read/write 타임아웃 **5초**.
- **발송은 동기**입니다 — 비동기면 발송 실패가 조용히 묻히기 때문입니다.
- 자격증명(`MAIL_SMTP_*`)이 없어도 컨텍스트는 기동합니다(전부 빈 기본값 허용). 실제 발송 시점에만 실패합니다.

## 4. BOJ 스크래핑 (BojService)

`global/boj/BojService.java` — `scrapeBojAssignmentScoreboards(requiredUrl, practiceUrl)`이 Lambda `scraper` 함수를 호출(최대 5회 재시도)해 그룹 연습 스코어보드를 `BojAssignmentScoreboardDto`로 파싱합니다. 스터디 과제 채점(`StudyAsyncService`)에 사용됩니다.

`application.yml`의 `boj.username/password`(`BOJ_USERNAME`/`BOJ_PASSWORD`) 프로퍼티가 있으나, 실제 스크래핑은 Lambda에 위임되어 있습니다.

## 5. S3 (S3Service)

`global/aws/S3Service.java` — 파일은 서버를 거치지 않고 **presigned URL로 클라이언트가 직접 업로드/다운로드**합니다:

| 메서드 | 유효기간 |
|--------|----------|
| `generateUploadPresignedUrl(key, contentType)` | 10분 (PUT) |
| `generateDownloadPresignedUrl(key)` | 60분 (GET) |
| `delete(key)` | — |

첨부/이미지 메타데이터는 `domain/common/`의 `Attachment`, `Image` 엔티티로 관리하며, 공지사항 등에서 `PresignedUrlResponse`로 URL을 내려줍니다. 멀티파트 최대 크기는 25MB (`application.yml`).

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [SCHEDULER.md](SCHEDULER.md) - Lambda 호출을 트리거하는 스케줄러
- [INFRASTRUCTURE.md](INFRASTRUCTURE.md) - 환경변수 주입 방식
