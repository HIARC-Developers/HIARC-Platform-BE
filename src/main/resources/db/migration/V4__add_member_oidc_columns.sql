-- LinearSolve OIDC 전환에 따른 member 컬럼 추가 (additive)
--
-- 컬럼명은 Member 엔티티의 물리명 기준
-- (oauth_provider = @Enumerated(STRING) OauthProvider, email_verified_at = LocalDateTime).

-- provider 구분 컬럼. 기존 회원은 전부 Google 로그인으로 만들어졌으므로 GOOGLE 로 채운다.
-- 이 값이 GOOGLE 인 계정만 LinearSolve 로 1회 재바인딩될 수 있다(계정 탈취 방어).
ALTER TABLE member
    ADD COLUMN IF NOT EXISTS oauth_provider VARCHAR(20) NOT NULL DEFAULT 'GOOGLE';

-- 홍익대 이메일 인증 완료 시각. null 이면 signup 이 차단된다.
ALTER TABLE member
    ADD COLUMN IF NOT EXISTS email_verified_at TIMESTAMP(6);

-- (provider, oauth_id) 유니크. 엔티티에는 선언되어 있지 않으므로 이 마이그레이션이 유일한 생성 지점이다.
-- 중복이 있으면 여기서 실패하고 트랜잭션이 롤백되어 기동이 중단된다.
-- 배포 전 사전 점검 쿼리는 docs/oidc-signup/OPERATIONS.md §4 참고.
CREATE UNIQUE INDEX IF NOT EXISTS ux_member_oauth ON member (oauth_provider, oauth_id);

-- 참고: oauth_provider 는 Google → LinearSolve 재바인딩을 1회로 제한하는 마이그레이션 안전장치다.
-- 전 회원 이행이 끝나면(GOOGLE 잔여 0건) 제거를 검토할 수 있다.
--   SELECT oauth_provider, COUNT(*) FROM member GROUP BY oauth_provider;
--
-- 기존 회원의 email_verified_at 백필은 운영 판단이 필요해 여기 넣지 않았다.
-- 적용하기로 하면 별도 마이그레이션으로 추가한다 (OPERATIONS.md §4-1).
