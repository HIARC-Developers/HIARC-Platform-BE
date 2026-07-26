# TESTING.md

이 문서는 HIARC-Platform-BE 프로젝트의 테스트 현황과 작성 가이드를 설명합니다.

## 현황 (2026-07 기준)

**테스트 스위트가 사실상 없습니다.** `src/test`에는 기본 컨텍스트 로드 테스트 1개만 존재합니다:

```java
// src/test/java/com/hiarc/hiarc/HiarcApplicationTests.java
@SpringBootTest
class HiarcApplicationTests {
    @Test
    void contextLoads() {}
}
```

- CI(`./gradlew clean build`)가 이 테스트를 실행하지만, 실질적인 테스트 게이트는 없는 상태입니다.
- 확립된 테스트 컨벤션(네이밍, 픽스처, 계층 구분)도 아직 없습니다.

## 가용 도구 (build.gradle에 이미 포함)

| 라이브러리 | 용도 |
|-----------|------|
| JUnit 5 (spring-boot-starter-test) | 테스트 프레임워크 |
| AssertJ 3.25.3 | 검증 (`assertThat`) |
| Mockito (starter-test 포함) | 목 객체 |
| spring-security-test | `@WithMockUser` 등 보안 테스트 |
| H2 (runtimeOnly) | 인메모리 DB |

Testcontainers는 **없습니다**.

---

## 테스트 작성 가이드 (제안)

> 아래는 확립된 컨벤션이 아니라, 현재 코드 구조에 맞춰 테스트를 추가할 때의 권장 방향입니다.

### 우선순위

1. **도메인 단위 테스트** (가장 가치 높고 저렴): 엔티티/VO의 비즈니스 로직은 순수 자바라 스프링 없이 테스트 가능
   - `Study.getStudyStatus()` — 모집/진행 기간별 상태 도출
   - `SemesterMember.updateApplicationStatusWithMemberRole()` — 승인 시 역할 전이
   - `DateRange` 등 VO의 기간 판정
2. **서비스 단위 테스트**: 리포지토리·`MemberUtil`을 Mockito로 목킹. 가드절(`GeneralException` 발생 조건) 검증에 집중
3. **통합 테스트**: `@SpringBootTest` + `@ActiveProfiles("local")` (permitAll `LocalWebSecurityConfig` 적용) + H2 데이터소스 구성

### 주의사항

- `local` 프로필은 `datasource` 그룹을 포함하지 않으므로, 통합 테스트에는 `src/test/resources`에 H2 데이터소스를 정의한 테스트 전용 설정이 필요합니다.
- `test` 프로필은 **dev 서버 배포용**입니다 ([INFRASTRUCTURE.md](INFRASTRUCTURE.md)). 테스트 코드에서 `@ActiveProfiles("test")`를 쓰면 실제 PostgreSQL 환경변수를 요구하므로 사용하지 마세요.
- 인증이 필요한 로직은 `SecurityContextHolder` 기반 `MemberUtil`을 목킹하거나 spring-security-test의 `@WithMockUser(username = "<memberId>")`를 사용합니다 (`MemberUtil`은 `auth.getName()`을 memberId로 파싱).
- 스케줄러 로직(`RatingSchedulerService`, `MemberSchedulerService`)은 `@Scheduled` 트리거와 무관하게 public 메서드를 직접 호출해 테스트합니다.

### 컨벤션 제안

- 위치: `src/test/java`에 프로덕션과 동일한 패키지 구조
- 클래스명: `{대상클래스}Test`
- 메서드: given-when-then 구조, 한국어 `@DisplayName` 허용
- 검증은 AssertJ `assertThat` / 예외는 `assertThatThrownBy(...).isInstanceOf(GeneralException.class)`

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [DOMAIN.md](DOMAIN.md) - 테스트 대상 도메인 로직 구조
- [DEPLOYMENT.md](DEPLOYMENT.md) - CI 검증 단계
