# DEPLOYMENT.md

이 문서는 HIARC-Platform-BE 프로젝트의 CI/CD 파이프라인과 PR 자동화를 설명합니다.

## 배포 개요

| 브랜치 | 워크플로 | 배포 대상 | 프로필 |
|--------|----------|-----------|--------|
| `develop` (기본) | `.github/workflows/develop-build-and-deploy.yml` | EC2 `/home/ec2-user/dev`, 포트 8081 | `test` |
| `main` | `.github/workflows/production-build-and-deploy.yml` | EC2 `/home/ec2-user/prod`, 포트 8080 | `prod` |

두 워크플로는 동일한 파이프라인이며 대상 디렉토리/컴포즈 파일/GitHub Environment만 다릅니다.

### 파이프라인 단계

1. Checkout → JDK 25 (temurin) 세팅
2. `./gradlew clean build` — **이것이 유일한 검증 게이트다.** 별도 PR 검증 워크플로가 없어 테스트는 `develop`/`main` 에 push 된 **뒤에야** 돈다 (테스트는 1307건 — [TESTING.md](TESTING.md)). 여기서 깨지면 이후 도커 빌드·배포 단계는 실행되지 않는다
3. Docker Hub 로그인 → 메타데이터 추출 (**이미지 태그 = 커밋 SHA**, `IMAGE_NAME: hiarc-platform-server`)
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

### 롤백

별도 롤백 워크플로는 없습니다. 이미지 태그가 커밋 SHA이므로, EC2에서 `IMAGE_REFERENCE`를 이전 SHA로 지정해 `docker compose up -d` 하거나 이전 커밋을 다시 push하는 방식입니다.

---

## PR 자동화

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

`scripts/pre-commit` — `./gradlew updateGitHooks`(또는 아무 빌드)가 `.git/hooks`에 자동 설치:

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
