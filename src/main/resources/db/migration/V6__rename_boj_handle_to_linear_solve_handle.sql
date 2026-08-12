-- boj_handle → linear_solve_handle 컬럼 개명
--
-- 값은 이전부터 LinearSolve 핸들이었다 — 이름만 실체에 맞춘다.
-- Member.createGuestOf 가 OIDC 클레임의 handle 을 넣고, 로그인마다
-- syncLinearSolveHandle 이 provider 가 내려준 정규화 핸들로 갱신해 왔다.
--
-- ⚠️ 이 마이그레이션은 additive 가 아니다 — 배포 후 롤백 금지
--
--   다른 마이그레이션과 달리 컬럼 rename 은 "이전 이미지에서도 동작하는" 변경이 아니다.
--   적용 후 이전 이미지로 롤백하면 그 코드가 boj_handle 을 찾다가
--   Hibernate ddl-auto: validate 에서 기동에 실패한다.
--   (롤백은 이미지 태그를 되돌릴 뿐이고 DB 는 되돌아가지 않는다.)
--
--   되돌려야 한다면 역방향 마이그레이션을 새 버전으로 추가하는 수밖에 없다.
--   배포 전 운영 안내는 docs/linearsolve-foundation/PLAN.md §6.1 참고.
--
-- 멱등성: 개명이 이미 끝난 DB(=boj_handle 이 없는 DB)에서는 조용히 no-op 이다.
--         PostgreSQL 에 ALTER TABLE ... RENAME COLUMN IF EXISTS 가 없어 DO 블록으로 감쌌다.
--         table_schema='public' 을 명시한다 — 이 DB 는 Supabase 라 auth/storage/realtime
--         스키마가 함께 있고, 스키마를 안 거르면 엉뚱한 테이블을 볼 수 있다.

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'member' AND column_name = 'boj_handle'
    ) THEN
        ALTER TABLE member RENAME COLUMN boj_handle TO linear_solve_handle;
    END IF;
END $$;

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'semester_member' AND column_name = 'boj_handle'
    ) THEN
        ALTER TABLE semester_member RENAME COLUMN boj_handle TO linear_solve_handle;
    END IF;
END $$;
