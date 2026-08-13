-- announcement 에 LinearSolve 공지 동기화 상태 네 컬럼을 추가한다
--
-- 왜 필요한가
--   공지 upsert(PUT /studies/{id}/notices/{external_id})는 external_id 기준 멱등이라 재시도가 안전하지만,
--   회수(DELETE)하려면 LinearSolve 가 부여한 notice_id 가 필요하다. 공개→비공개 전환·공지 삭제 시
--   이 값이 없으면 이미 올라간 공지를 내릴 방법이 없다.
--
--   무엇보다 LinearSolve 에 공지 조회 API 가 없다 — 실제 상태와 대조(reconcile)할 수단이 아예 없어서
--   이 컬럼들이 "무엇이 올라가 있는가" 의 유일한 근거다.
--
-- 왜 별도 테이블이 아닌가 (부록 A D32)
--   공지 1건 : LinearSolve 공지 1건이고 upsert 가 멱등이라 인라인으로 충분하다.
--   reconcile 이 불가능한 이상 이력을 쌓아 봐야 대조할 상대가 없다.
--
-- Announcement.linearSolveSyncState 는 @Embeddable 이라 announcement 테이블에 인라인된다
-- (ApplicationForm 이 같은 방식으로 인라인돼 있다 — V1 baseline 참고).
--
-- 컬럼별 의미
--   linear_solve_notice_id      LinearSolve 가 부여한 공지 id. NULL = 올라간 적 없음 또는 회수됨
--   linear_solve_synced_at      마지막 upsert 성공 시각 (timestamptz — V8 stats_cursor_at 과 같은 매핑)
--   linear_solve_sync_failed_at 마지막 실패 시각. 성공하면 NULL 로 지운다
--   linear_solve_sync_error     실패 사유 또는 author_fallback 같은 특기 사항. varchar(500),
--                               초과분은 애플리케이션이 저장 전에 잘라낸다
--
-- 성공과 실패를 각각 남기는 이유
--   실패를 성공으로 덮어쓰면 "언제부터 갈라졌는가" 를 잃는다. 반대로 성공 시에는 실패 기록을 지운다 —
--   더 조치할 것이 없는데 운영 화면에 남아 있으면 노이즈다.
--
-- 기존 행은 NULL 이다
--   백필하지 않는다. LinearSolve 가 부여하는 값이라 우리가 지어낼 수 없다.
--   최초 배포 후 대상 공지를 한 번씩 동기화하면 채워진다 — 절차는 OPERATIONS.md 참고.
--   로컬 검증 DB(dev 사본) 실측: 동기화 대상 공지 56건(그중 회차 공지 48건).
--   배포 전 운영 DB 에서 다시 확인할 것:
--     SELECT count(*) FROM announcement a JOIN study s ON s.study_id = a.study_id
--      WHERE a.announcement_type = 'STUDY' AND a.is_public AND s.is_public;
--
-- 멱등: IF NOT EXISTS. additive 라 롤백해도 무해하다.

ALTER TABLE announcement ADD COLUMN IF NOT EXISTS linear_solve_notice_id character varying(255);
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS linear_solve_synced_at timestamp(6) with time zone;
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS linear_solve_sync_failed_at timestamp(6) with time zone;
ALTER TABLE announcement ADD COLUMN IF NOT EXISTS linear_solve_sync_error character varying(500);
