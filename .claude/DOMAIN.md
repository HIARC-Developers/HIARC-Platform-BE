# DOMAIN.md

이 문서는 HIARC-Platform-BE 프로젝트의 도메인 아키텍처, 개발 가이드, 코딩 컨벤션을 설명합니다.

---

## 패키지 구조

루트 패키지는 `com.hiarc.hiarc`이며, 최상위는 `domain/`(비즈니스 모듈)과 `global/`(공통 인프라) 두 트리로 나뉩니다.

**도메인 목록** (`com.hiarc.hiarc.domain.*`):
`announcement`, `auth`, `award`, `common`(공유 요소), `member`, `rating`, `recruitment`, `schedule`, `semester`, `study`

### 도메인별 계층 구조

```
domain/[domain]/
├── api/            # REST 컨트롤러
├── application/    # 애플리케이션 서비스 (@Service)
├── dao/            # 리포지토리 (Spring Data JPA + QueryDSL)
├── domain/         # JPA 엔티티, enum
│   └── vo/         # @Embeddable 값 객체
└── dto/
    ├── request/    # 요청 DTO
    └── response/   # 응답 DTO
```

대표 예시 (가장 규모가 큰 study 도메인):

```
domain/study/
├── api/            AdminStudyController, CommonStudyController,
│                   InstructorStudyController, StudentStudyController, StudyExcelController
├── application/    AdminStudyService, CommonStudyService, InstructorStudyService,
│                   StudentStudyService, StudyExcelService, StudyPermissionEvaluator,
│                   LectureCommandService
├── dao/            StudyRepository(+Custom/+Impl), StudentRepository(+Custom/+Impl),
│                   LectureRepository, StudyGroupRepository
├── domain/         Study, Student, Lecture, Assignment, StudyGroup, StudyRecruitment
│   └── vo/         ScheduledDay, WeeklyStatus
└── dto/request|response/
```

- 모든 도메인이 모든 계층을 갖지는 않습니다. `auth`, `recruitment`, `schedule`은 자체 엔티티 없이 다른 도메인의 엔티티를 재사용합니다. 다만 `auth`는 엔티티 없이도 `domain/service/`를 가집니다 — 홍익대 이메일 허용 도메인 정책(`HongikEmailPolicy`)이 무상태 순수 규칙이라 서비스가 아니라 도메인 계층에 놓였습니다.
- `domain/common/`에는 공유 요소가 있습니다: `BaseEntity`, `Attachment`, `Image`, `role/`(`MemberRole`, `AdminRole`), `status/`(`ActiveStatus`, `ApplicationStatus`), `vo/time/`(`DateRange`, `DateTimeRange`, `TimeRange`).
- `global/` 구조: `common/apiPayload/`(응답 규격), `common/exception/`, `config/`, `security/`(`jwt/`, `oauth2/`, `cookie/`), `redis/`, `mail/`, `aws/`, `linearsolve/`, `properties/`, `util/`.

### 도메인 간 통신

**읽기는 직접, 쓰기는 이벤트**가 원칙입니다 ([EVENT.md](./EVENT.md) 참조):

- 크로스 모듈 **조회**는 다른 모듈의 리포지토리/QueryService를 직접 호출합니다 (사유 주석 권장).
- 크로스 모듈 **상태 전파(쓰기)**는 Spring Modulith 이벤트 레지스트리 기반 도메인 이벤트로 처리합니다 —
  `domain/<ctx>/domain/event/`의 record 발행 → `application/handler/*EventHandler`의 `@ApplicationModuleListener`가 수신.
  핸들러 이름은 성격에 따라 갈립니다 — 크로스 도메인 내부 전파는 `*EventHandler`, **외부 시스템 연동은 `*EventListener`**.
  LinearSolve 연동 리스너 셋(팀 자동 가입·스터디 프로비저닝·공지 동기화)은 #192 에서 지웠고, 지금 핸들러는
  `SemesterEventHandler`·`RatingEventHandler`(member)와 `SemesterMemberApprovedEventHandler`(rating) 셋입니다.
  외부 연동 리스너를 새로 만들 때 이 이름 규칙을 따릅니다.
- 구 `global/util` 공유 커널은 해체되어 각 모듈로 이동했습니다: `SemesterQueryService`(semester),
  `RatingQueryService`(rating), `LectureCommandService`(study),
  `RecruitmentValidator`(recruitment). **`global/util`에는 SecurityContext 현재 사용자 조회기인 `MemberUtil`만 잔류**합니다.
- `@Async` 사용처는 `@ApplicationModuleListener` 핸들러뿐입니다(애너테이션이 `@Async` 를 포함한다). 그래서 `AsyncConfig` 는 남겨 둡니다.

#### 회차(`Lecture`) 소유권 — announcement → study

`Lecture`는 study 도메인의 엔티티지만, 회차를 만드는 컨트롤러가 따로 없어 **생명주기가 오랫동안 announcement
쪽에 흩어져 있었습니다.** 회차는 지금도 STUDY 타입 공지를 `lectureRound`와 함께 생성·수정할 때만 만들어집니다.

이제 명령은 전부 `LectureCommandService`(study)가 소유하고, `AdminAnnounceService`는 **위임만** 합니다:

```
[before]  AdminAnnounceService ──직접──> Lecture.create / lectureRepository.save / delete
[after]   AdminAnnounceService ──위임──> LectureCommandService.createLecture / deleteLecture / moveWeeklyStatus
```

`AdminAnnounceService`에서 `LectureRepository` 주입이 사라졌습니다 — announcement 모듈은 더 이상 회차를 직접
만들거나 지우지 않습니다. **API 계약(URL·요청·응답)은 한 글자도 바뀌지 않았습니다**(클라이언트 무변경이 전제였습니다).
따라서 announcement → study 방향은 여전히 쓰기를 포함하지만, 그 쓰기가 **service 경계 하나로 좁혀졌습니다.**

---

## Domain (Entity, VO)

### 엔티티 구현

```java
// domain/member/domain/MemberV3.java
@Getter
@Entity
@Table(name = "member_v3")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberV3 {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "member_v3_id")
    private Long id;                       // 1,000,000 부터 (V16) — 구 member 번호와 겹치지 않는다

    @Column(name = "solvedac_user_id", nullable = false)
    private Long solvedAcUserId;           // solved.ac 계정 번호 (1차 키)

    private String handle;                 // solved.ac 핸들. 다른 회원에게 넘어가면 null
    private OffsetDateTime handleStaleAt;  // 핸들을 비운 시각

    @Enumerated(EnumType.STRING)
    private MemberRole memberRole;

    private LocalDateTime emailVerifiedAt; // null 이면 signup 차단

    // 풍부한 도메인 메서드
    public static MemberV3 createGuestOf(SolvedAcMemberInfo info) { ... }
    public void syncHandle(String handle) { ... }         // 핸들 갱신 + handleStaleAt 비우기
    public void releaseHandle(OffsetDateTime now) { ... } // 옛 핸들 내주기
    public boolean isSameAccount(SolvedAcMemberInfo info) { ... }
    public boolean isOfficialAccount(Long officialSolvedAcUserId) { ... }
    public void verifyEmail(String email) { ... }         // email + emailVerifiedAt 동시 기록
    public void completeSignup() { ... }
    public void updateMemberRole(MemberRole memberRole) { ... }
}
```

> `createGuestOf`는 **`OAuth2User`가 아니라 `SolvedAcMemberInfo(solvedAcUserId, handle)` record**를 받습니다 — 엔티티가 Spring
> Security 타입에 의존하지 않게 하려는 의도이며, 픽스처·서비스 모두 이 경계를 지납니다. 핸들은 사용자 입력이 아니라 solved.ac
> `/me` 에서 오고, `email`은 홍익대 이메일 인증 성공 시에만 채워집니다 ([SECURITY.md](./SECURITY.md)).
> 유니크 인덱스 `ux_member_v3_solvedac_user_id`·`ux_member_v3_handle`(`lower(handle)`)은 엔티티에 선언되어 있지 않고
> V16 마이그레이션이 유일한 생성 지점입니다 — 테스트(H2)에서는 강제되지 않으므로 PostgreSQL 동작은 `migrationTest` 가 봅니다.
>
> **구 회원은 `LegacyMember`(`@Immutable`, `member` 테이블)** 로 읽기 전용 매핑합니다. #196 이후 `member`, `semester_member`,
> 구 레이팅(`rating`·`rating_v2`, `season_score`·`season_score_v2`, `event_score`·`event_score_v2`)에는 쓰지 않습니다.
> 레이팅은 `rating_v3`·`season_score_v3`·`event_score_v3`·`solved_problem_v3` 에 쌓습니다([SCHEDULER.md](./SCHEDULER.md) 레이팅 갱신 큐). 지난 스터디·수강생·수상·공지 작성자처럼 V3 컬럼이 비어 있는 행은
> `legacy*` 읽기 전용 연관(`insertable=false, updatable=false`)으로 구 회원을 읽고, 응답은 `MemberDisplay.of(v3, legacy)` 로 만듭니다
> (V3 를 먼저 보고, 구 회원이면 `memberId` 는 null). 구 회원과 새 회원은 이어 붙이지 않으므로 두 엔티티 사이에 연관이 없습니다.

컨벤션:

- PK는 `@Id` + `GenerationType.IDENTITY`, 컬럼명은 `@Column(name = "xxx_id")`로 명시
- enum 필드는 항상 `@Enumerated(EnumType.STRING)`
- `@NoArgsConstructor(access = AccessLevel.PROTECTED)`로 임의 생성 차단, 생성은 정적 팩토리 메서드(`MemberV3.createGuestOf`, `SemesterMemberV3.createPendingSemesterMember` 등) + private `@Builder` 조합
- **풍부한 도메인 모델**: 비즈니스 로직을 최대한 엔티티에 배치
  - `Study.getStudyStatus()` — 모집/진행 기간으로부터 `ActiveStatus` 도출
  - `Semester.close()/start()/prepare()`, `Semester.createNextSemester()` — 상태 전이 (`createSemester`는 날짜로 초기 상태 파생)
  - `SemesterMemberV3.updateApplicationStatus()` — 상태 변경 + `registerEvent(...)` 발행. 연관 `MemberV3`의 역할은
    직접 변이하지 않고 이벤트 핸들러가 파생합니다 ([EVENT.md](./EVENT.md))
  - `SemesterMemberV3.updateAdminRole()` — 학기별 운영진 직책만 기록합니다. `MemberV3`의 등급·직책 반영은 호출
    서비스가 `SemesterMemberAdminRoleChangedEvent`를 발행하고 핸들러가 파생합니다 (현재 학기일 때만 발행)
- **등급 리터럴 금지**: `MemberRole.ADMIN`/`REGULAR`/`ASSOCIATE`를 서비스 계층에서 직접 지정하지 않습니다.
  파생은 `MemberRolePolicy.derive(adminRole, applicationStatus)` 하나로 수렴합니다 (예외는
  [SECURITY.md](SECURITY.md)의 「등급은 항상 파생값입니다」 참고)
- 모든 엔티티가 PROTECTED 생성자 + private `@Builder` + 정적 팩토리를 따릅니다 (public 빌더/setter 금지 —
  `Rating`/`MemberV3`/`Study`/`Student`/`Semester` 전부 정리 완료). 무상태 순수 정책은 `@DomainService`
  (`domain/<ctx>/domain/service/`, 예: `MemberRolePolicy`)로 둡니다. 엔티티 여러 개를 함께 보는 판정도 여기에 둡니다
  (예: `SolvedAcIdentityResolver` — 같은 계정의 회원과 같은 핸들을 쥔 회원을 받아 무엇을 할지 정합니다. 리포지토리는 주입하지 않고
  조회·저장은 서비스가 합니다. `SolvedProblemScoringPolicy` — 레이팅·시즌 점수·이벤트 점수·풀이 원장을 함께 보고 새 풀이의 점수를
  나눕니다. 원장에 이미 있는 행은 호출자가 한 번에 읽어 넘깁니다). 회원 한 명의 레이팅 안에서 끝나는 규칙(티어와 디비전, 점수 더하기,
  일일 스트릭, 피드 커서)은 `RatingV3` 메서드에, 풀이 원장 행 생성과 취소 표시는 `SolvedProblemV3` 에 둡니다.
- 소프트 삭제 패턴은 **사용하지 않습니다**. 삭제는 하드 삭제이며, 라이프사이클은 상태 enum(`ActiveStatus`, `ApplicationStatus`)으로 표현합니다.

> **주의 (컨벤션 vs 현실)**
> - `BaseEntity`는 감사 필드 + `AbstractAggregateRoot`(이벤트 버퍼)를 제공합니다. `Semester`/`SemesterMemberV3`는
>   상속하지만, `MemberV3`/`Study`는 아직 상속하지 않습니다 — 두 엔티티에서 `registerEvent`가 필요해지면 감사 컬럼 추가와 함께
>   상속을 결정하세요(D3). 감사자(`@CreatedBy`/`@LastModifiedBy`)는 #196 부터 `MemberV3` 이고 컬럼은 `created_member_v3_id`·
>   `modified_member_v3_id` 입니다. 구 감사 컬럼은 필요한 곳만 읽기 전용으로 따로 매핑합니다(예: `Announcement.legacyCreatedBy`).

### 값 객체 (VO)

`@Embeddable` VO를 `domain/common/vo/time/`(공용) 또는 각 도메인의 `domain/vo/`에 두고, 엔티티에는 `@Embedded` + `@AttributeOverrides`로 컬럼을 매핑합니다:

```java
// domain/study/domain/Study.java
@Embedded
@AttributeOverrides({
    @AttributeOverride(name = "startDate", column = @Column(name = "study_start_date")),
    @AttributeOverride(name = "endDate", column = @Column(name = "study_end_date"))
})
private DateRange dateRange;
```

`DateRange`는 `isBeforeRange()/isRangeNow()/isAfterRange()` 같은 기간 판정 메서드를 제공합니다.

### 학기 모델

- `Semester`(`domain/semester/domain/`): `semesterYear` + `SemesterType`(FIRST/SECOND), 상태는 `ActiveStatus`(PREPARING/IN_PROGRESS/CLOSED)
- `SemesterMemberV3`(`semester_member_v3`): `MemberV3` ↔ `Semester` 연결 엔티티이자 **가입 당시 회원 정보의 스냅샷**. 학기별 `ApplicationStatus`, `AdminRole`을 보유하며 `createPendingSemesterMember` / `createApprovedSemesterMember` / `createAdminSemesterMember` 정적 팩토리로 생성
- `LegacySemesterMember`(`semester_member`, `@Immutable`): 전환 전 학기 명단. 지난 기록으로 남긴 `SeasonScoreV2` 매핑만 가리킵니다

---

## Dao (Repository)

### 3-파일 커스텀 리포지토리 패턴

기본 CRUD와 파생 쿼리는 Spring Data JPA, 복잡한 쿼리는 QueryDSL 커스텀 구현체를 사용합니다:

```java
// 1. Repository — domain/study/dao/StudyRepository.java
public interface StudyRepository extends JpaRepository<Study, Long>, StudyRepositoryCustom {
    List<Study> findAllByInstructor(MemberV3 member);
    Optional<Study> findByIdAndInstructorId(Long studyId, Long instructorId);
}

// 2. Custom 인터페이스 — StudyRepositoryCustom.java

// 3. 구현체 — StudyRepositoryImpl.java
@RequiredArgsConstructor
public class StudyRepositoryImpl implements StudyRepositoryCustom {
    private final JPAQueryFactory queryFactory;   // 빈: global/config/QueryDslConfig.java
}
```

### QueryDSL 컨벤션

- Q클래스는 static import (`import static ...QStudy.study;`)
- 동적 조건은 null 반환 `BooleanExpression` 헬퍼 메서드로 구성:

```java
private BooleanExpression semesterIdEq(Long semesterId) {
    return semesterId != null ? study.semester.id.eq(semesterId) : null;
}
```

- 카운트 쿼리는 `select(entity.count())` + `.fetchFirst()`
- 페이지네이션은 수동 `PageImpl` 조립
- 조회 결과는 응답 DTO로 즉시 변환 (`AllStudyResponse::from` 매핑 또는 QueryDSL `Projections` 생성자 프로젝션 — `RatingV3RepositoryCustomImpl`, `SemesterMemberV3RepositoryImpl` 참고)
- 벌크 업데이트는 `@Modifying @Query` JPQL 사용 (`RatingV3Repository.resetAllDailyScoreAndStreak`)

> **주의**: `StudyRepositoryImpl.findAllWithInstructor`처럼 전체 fetch 후 메모리에서 정렬·subList 하는 메서드가 있습니다. 새 쿼리는 DB 측 `offset().limit()`을 우선 사용하세요.

---

## Application (Service)

디렉토리: `domain/[domain]/application/`

```java
@Service
@RequiredArgsConstructor
public class StudentStudyService {
    private final StudyRepository studyRepository;
    private final MemberUtil memberUtil;

    @Transactional(readOnly = true)
    public MyStudyDetailResponse getMyStudyDetail(Long studyId) {
        Study study = studyRepository.findById(studyId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.STUDY_NOT_FOUND));
        ...
    }
}
```

컨벤션:

- `@Service @RequiredArgsConstructor` + 생성자 주입
- `@Transactional`은 **메서드 단위**로: 조회는 `@Transactional(readOnly = true)`, 쓰기는 `@Transactional`
- 검증은 가드절 + `new GeneralException(ErrorStatus.XXX)` ([EXCEPTION.md](EXCEPTION.md) 참고)
- 현재 사용자는 `global/util/MemberUtil.java`의 `getCurrentMemberId()` / `getCurrentMember()`로 조회 (둘 다 `Optional` 반환). 커스텀 ArgumentResolver나 `@CurrentUser` 어노테이션은 없습니다.

### 역할(대상)별 서비스 분리 패턴

동일 도메인 내에서 **API 사용 대상별로** 서비스·컨트롤러를 분리하는 것이 핵심 컨벤션입니다:

| 접두사 | 대상 | 예시 |
|--------|------|------|
| `Admin` | 관리자 (`/admin/**`) | `AdminStudyService`, `AdminMemberService`, `AdminRecruitmentService` |
| `Student` | 스터디 수강생 | `StudentStudyService` |
| `Instructor` | 스터디장(강사) | `InstructorStudyService` |
| `Common` | 공용 조회 | `CommonStudyService` |
| (없음) | 일반 사용자 | `AuthService`, `RecruitmentService` |

부가 서비스는 역할과 별개로 분리합니다: `StudyExcelService`/`MemberExcelService`(엑셀), `RatingBatchScheduler`/`RatingRefreshEnqueueScheduler`/`RatingRefreshWorker`/`SemesterRolloverScheduler`(스케줄러).

스터디 소유권 검증은 `domain/study/application/StudyPermissionEvaluator.java`(`isInstructor`/`isStudent`)와 `MemberUtil.validateStudyAdmin/validateLectureAccess`를 사용합니다.

---

## API (Controller)

디렉토리: `domain/[domain]/api/`

```java
// domain/study/api/StudentStudyController.java
@Tag(name = "스터디 수강생", description = "스터디 수강생 관련 API")
@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class StudentStudyController {

    private final StudentStudyService studentStudyService;

    @Operation(summary = "내 스터디 상세 정보 조회", description = "...")
    @PreAuthorize("hasAnyRole('ASSOCIATE', 'REGULAR', 'ADMIN')")
    @GetMapping("/{studyId}/me")
    public ResponseEntity<MyStudyDetailResponse> getMyStudyDetail(@PathVariable Long studyId) {
        return ResponseEntity.ok(studentStudyService.getMyStudyDetail(studyId));
    }
}
```

컨벤션:

- 클래스에 `@Tag`, 모든 핸들러에 `@Operation(summary, description)` — springdoc 기반 Swagger 문서화
- 라우팅: 일반 사용자 `/{resource}`, 관리자 `/admin/{resource}` (컨트롤러도 서비스와 동일하게 대상별 분리)
- 메서드 보안: `@PreAuthorize("hasAnyRole(...)")` — `WebSecurityConfig`의 `@EnableMethodSecurity`로 활성화. `/studies/**`는 URL 레벨에서 permitAll이므로 **메서드 레벨 검사가 실질 방어선**입니다.
- 요청 본문은 `@RequestBody @Valid`, 페이징은 `Pageable` 직접 수용

> **주의 (응답 스타일 혼재)**: `ResponseEntity<DomainResponse>`로 DTO를 직접 반환하는 스타일과 `ApiResponse<T>` 엔벨로프를 쓰는 스타일이 공존합니다. 오류 응답은 항상 `ApiResponse` 형식입니다. 새 API는 해당 도메인의 기존 컨트롤러 스타일을 따르세요.

---

## DTO

디렉토리: `domain/[domain]/dto/request/`, `domain/[domain]/dto/response/`

- DTO는 반드시 `record` 사용
- 요청 DTO: Jakarta Validation 어노테이션 부착

```java
public record CreateStudyRequest(
        @NotNull String name,
        @NotNull Long semesterId,
        @NotNull LocalDate startDate,
        ...
        String precaution,          // 선택 필드는 어노테이션 없음
        @NotNull Boolean isPublic) {}
```

- 응답 DTO: 정적 팩토리 메서드로 매핑 로직을 DTO에 배치 (별도 매퍼 클래스 없음)

```java
public record AllStudyResponse(Long studyId, String studyName, ...) {
    public static AllStudyResponse from(Study study) {
        return new AllStudyResponse(study.getId(), study.getName(), ...);
    }
}
```

- 네이밍: 단일 엔티티 변환은 `from(entity)`, 여러 인자 조립은 `of(...)`
- 엔티티는 DTO에 의존하지 않음 (단방향 의존성)

---

## 검증 (Validation)

1. **컨트롤러/DTO 레벨** — `@Valid` + Jakarta 어노테이션. 실패 시 `GlobalExceptionHandler`가 400 + `ApiResponse.ofValidationErrors`로 응답
2. **보안 레벨** — `@PreAuthorize` 역할 검사, `StudyPermissionEvaluator`/`MemberUtil` 소유권 검사
3. **서비스 레벨** — DB 조회 기반 검증 (존재/중복/기간/상태). 가드절 + `GeneralException(ErrorStatus.*)`. 검증의 대부분이 이 계층에 있습니다.
4. **도메인 레벨** — 엔티티 메서드와 VO에 불변식·상태 전이 규칙 배치 (`Study.getStudyStatus`, `DateRange` 기간 판정 등)

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요로 돌아가기

관련 문서:

- [EXCEPTION.md](EXCEPTION.md) - 예외 처리 전략, API 응답 규격
- [SECURITY.md](SECURITY.md) - 역할 체계와 인가 규칙
- [SCHEDULER.md](SCHEDULER.md) - 스케줄러/비동기 서비스
- [TESTING.md](TESTING.md) - 테스트 작성 가이드
