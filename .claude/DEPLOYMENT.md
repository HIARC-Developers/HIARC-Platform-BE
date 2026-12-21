# DEPLOYMENT.md

이 문서는 HIARC-Platform-BE 프로젝트의 CI/CD 파이프라인과 PR 자동화를 설명합니다.

## 배포 개요

| 트리거 | 워크플로 | 배포 대상 | 프로필 |
|--------|----------|-----------|--------|
| `develop` push (기본 브랜치) | `.github/workflows/develop-build-and-deploy.yml` | EC2 `/home/ec2-user/dev`, 포트 8081 | `test` |
| 태그 `v*.*.*` push (GitHub Release 발행 시 자동) | `.github/workflows/production-build-and-deploy.yml` | EC2 `/home/ec2-user/prod`, 포트 8080 | `prod` |
| 수동 (`workflow_dispatch`, 버전 입력) | `.github/workflows/production-redeploy.yml` | 위 prod와 동일 — **빌드 없이** 기존 이미지 재배포 | `prod` |
| PR opened/sync (대상: `develop`/`main`) | `.github/workflows/pull_request_build.yml` | 배포 없음 — `./gradlew clean build` 검증만 | — |

빌드-배포 워크플로 2종은 동일한 파이프라인이며 트리거/이미지 태그 규칙/대상 디렉토리/컴포즈 파일/GitHub Environment만 다릅니다. **main 브랜치 push는 아무것도 트리거하지 않습니다** — 운영 배포는 오직 릴리스 태그로만 일어납니다 ([릴리스 절차](#릴리스-절차-운영-배포)).

### 파이프라인 단계

1. Checkout → JDK 25 (temurin) 세팅 + Gradle 캐시 복원 (`setup-java` 의 `cache: 'gradle'`, [PR Build Check](#pr-build-check-pull_request_buildyml) 참고)
2. `./gradlew clean build` — PR 시점에 `pull_request_build.yml` 이 같은 빌드를 먼저 돌리고 ([TESTING.md](TESTING.md)), push 후 이 단계가 최종 게이트다. 여기서 깨지면 이후 도커 빌드·배포 단계는 실행되지 않는다
3. Docker Hub 로그인 → 메타데이터 추출 (`IMAGE_NAME: hiarc-platform-server`). **이미지 태그**: dev = 커밋 SHA 7자리, prod = 릴리스 semver(`1.2.3`). `latest` 태그는 만들지 않는다 — 불변 태그라서 롤백 시 재pull이 안전하다
4. QEMU + Buildx로 **`linux/arm64`** 이미지 빌드 후 Docker Hub push (EC2가 t4g Graviton이므로 arm64 필수)
5. `appleboy/scp-action`으로 컴포즈 파일을 EC2에 복사
6. `appleboy/ssh-action`으로 EC2 접속:

```bash
docker pull ${IMAGE_REFERENCE}
docker compose -f docker-compose.{dev|prod}.yml -p {dev|prod} up -d
docker image prune -a -f
```

### GitHub Secrets (Environments: `develop`, `production`)

`DOCKERHUB_USERNAME`, `DOCKERHUB_TOKEN`, `EC2_HOST`, `EC2_USERNAME`, `EC2_SSH_PRIVATE_KEY`

애플리케이션 시크릿(DB, JWT 등)은 CI가 아니라 EC2의 `.env` 파일에서 주입됩니다 ([INFRASTRUCTURE.md](INFRASTRUCTURE.md)).

---

## 릴리스 절차 (운영 배포)

버전은 SemVer(`vX.Y.Z`)이고 **git 태그가 버전의 SSOT**입니다. `build.gradle`의 `version`(`0.0.1-SNAPSHOT`)은 bump하지 않습니다. 기능 추가 = MINOR, 버그픽스·핫픽스 = PATCH, 호환성 파괴급 = MAJOR.

1. develop → main PR을 생성하고 제목을 버전 그대로 붙인다 (예: `v1.2.0`). PR 자동화 2종은 base가 `develop`인 PR에만 동작하므로 릴리스 PR 제목을 덮어쓰지 않는다.
2. **Create a merge commit**으로 병합한다. **Squash 금지** — Squash하면 main이 develop과 영구 분기해 다음 릴리스 PR부터 과거 커밋이 전부 재등장한다. (일반 develop PR은 반대로 Squash and Merge.)
3. 이 병합은 아무 배포도 트리거하지 않는다 — prod 워크플로는 main push가 아니라 태그에 반응한다.
4. Releases → Draft a new release → 태그 `vX.Y.Z` (Create new tag on publish), **Target: `main`** (기본값이 develop이므로 반드시 변경), Generate release notes → Publish.
5. 태그 push 이벤트로 `production-build-and-deploy.yml`이 실행돼 `hiarc-platform-server:X.Y.Z` 이미지가 빌드·배포된다.

### 핫픽스

main에서 `fix/{이슈번호}-{설명}` 브랜치 → main으로 **Squash** 머지 → 같은 브랜치를 develop에도 머지 → 패치 릴리스(`vX.Y.(Z+1)`) 발행.

### 롤백

Actions → **Redeploy Production**(`production-redeploy.yml`)을 수동 실행하고 되돌릴 버전을 입력합니다. 빌드 없이 Docker Hub의 semver 이미지를 pull해 재배포하며, 해당 릴리스 태그를 체크아웃하므로 그 시점의 컴포즈 파일이 함께 배포됩니다.

**DB는 롤백되지 않습니다** — 마이그레이션은 이전 이미지에서도 동작하는 additive 변경만 허용합니다 ([db/migration/README.md](../src/main/resources/db/migration/README.md)). dev 서버는 이미지 태그가 커밋 SHA이므로 EC2에서 `IMAGE_REFERENCE`를 이전 SHA로 지정해 수동 재기동합니다.

---

## PR 자동화

### PR Build Check (`pull_request_build.yml`)

`develop`/`main` 대상 PR에 `./gradlew clean build`를 실행합니다. 릴리스 PR(develop → main)도 병합 전에 빌드 검증을 받습니다.

빌드 세 곳(PR, develop push, 태그 push) 모두 `setup-java` 의 `cache: 'gradle'` 로 `~/.gradle/caches` 와 `~/.gradle/wrapper` 를 캐시합니다.

- 키는 `*.gradle*`·`gradle-wrapper.properties` 해시입니다. 부분 일치 복원이 없어서 의존성을 바꾸면 그 첫 빌드는 전부 새로 받고 새 키로 저장합니다.
- PR 빌드는 기본 브랜치(develop) push 빌드가 저장한 캐시를 읽습니다. PR 에서 저장한 캐시는 그 PR 안에서만 쓰입니다.
- 7일 동안 아무도 읽지 않은 캐시는 GitHub 이 지웁니다. 그 뒤 첫 빌드는 캐시 없이 돌고 다시 저장합니다.

### PR Auto Fill (`pull_request_auto_fill.yml`)

PR opened/reopened (대상: `develop`) 시 `actions/github-script`로:

1. 브랜치명을 정규식 `^(feat|feature|fix|docs|refactor|chore|test|style|perf|build|ci)/(\d+)-.*$`으로 파싱 (불일치 시 건너뜀)
2. 이슈 번호로 GitHub 이슈 제목 조회, 앞의 gitmoji 제거
3. **PR 제목을 `<type>: <이슈 제목>`으로 설정** (`feature`는 `feat`으로 정규화)
4. PR 본문의 `{github-issue-placeholder-do-not-modify}` 토큰을 `close #<이슈번호>`로 치환

→ 브랜치명 컨벤션을 지키면 PR 제목·이슈 연결이 자동화됩니다. PR 템플릿(`.github/PULL_REQUEST_TEMPLATE.md`)의 placeholder 토큰을 지우지 마세요.

### PR Auto Assign (`pull_request_auto_assign.yml`)

`kentaro-m/auto-assign-action` + `.github/auto_assign.yml` — PR 작성자를 assignee로 자동 지정.

### 이슈 템플릿 (`.github/ISSUE_TEMPLATE/`)

`feature.yml`(✨), `bug.yml`(🐛), `refactor.yml`, `chore.yml`(🧹), `documentation.yml`(📝) — 제목에 gitmoji 접두사 + 대응 라벨 자동 부착. 이 gitmoji가 PR Auto Fill 단계에서 제거되는 대상입니다.

---

## 로컬 pre-commit 훅

`scripts/pre-commit` — `./gradlew updateGitHooks`(또는 아무 빌드)가 git 훅 디렉터리에 자동 설치. 위치는 `git rev-parse --git-path hooks` 로 찾습니다. 보통 `.git/hooks` 이고, git worktree 에서는 메인 저장소의 `.git/hooks`(모든 worktree 가 함께 씀), `core.hooksPath` 를 설정했다면 그 경로입니다. git 저장소가 아니면 설치를 건너뜁니다.

```sh
# 커밋 전 spotlessApply 실행 후, 스테이징돼 있던 파일을 다시 git add
./gradlew spotlessApply --daemon
```

포맷 위반은 커밋 시점에 자동 수정되므로, CI에서 포맷 때문에 실패하는 일은 드뭅니다.

---

## 참고 문서

상위 문서:

- [CLAUDE.md](../CLAUDE.md) - 프로젝트 전체 개요, Git 컨벤션

관련 문서:

- [INFRASTRUCTURE.md](INFRASTRUCTURE.md) - 배포 대상 인프라, 환경변수
- [TESTING.md](TESTING.md) - CI 검증 게이트 현황
