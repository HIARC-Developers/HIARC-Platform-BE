# EXTERNAL.md

이 문서는 HIARC-Platform-BE 프로젝트의 외부 서비스 연동을 설명합니다.

## 개요

외부 통신은 크게 두 갈래입니다:

1. **AWS Lambda 경유** — BOJ 스크래핑과 solved.ac 통계 조회는 별도 Lambda 함수에 위임하고, 이 서버는 AWS SDK로 Lambda를 호출만 합니다
2. **직접 HTTP 호출** — solved.ac 소속 확인 1건만 `RestTemplate`으로 직접 호출

Feign/WebClient는 사용하지 않으며, Discord·이메일 연동은 없습니다.

```
global/
├── aws/       LambdaService, S3Service
├── solvedac/  SolvedAcService, dto/
├── boj/       BojService
├── config/    AwsConfig
└── properties/ S3Properties, LambdaProperties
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
| `validateHandle(handle)` | `RestTemplate`으로 `https://solved.ac/api/v3/user/organizations` 직접 호출 | 가입 시 BOJ 핸들이 **"홍익대학교"** 조직 소속인지 검증. 아니면 `BOJ_USER_HAS_NO_ORGANIZATION` |
| `fetchProblemStats(handle)` | Lambda `solved-problem-stats` 호출 | 푼 문제 통계 → `SolvedProblemDto` |
| `fetchTier(handle)` | Lambda `solved-tier` 호출 | 티어 → `TierDto` |

`fetchProblemStats`/`fetchTier`는 레이팅 스케줄러가 주기 호출합니다 ([SCHEDULER.md](SCHEDULER.md)).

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
