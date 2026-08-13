-- 기존 회원 전원에게 rating_v2 를 만든다 (데이터 백필)
--
-- 왜 Flyway 인가
--   스키마든 데이터든 변경은 마이그레이션으로만 한다. "배포 후 수동 SQL" 을 전제하면
--   실행을 잊었을 때 조용히 어긋나고, 어느 환경에 적용됐는지 추적할 방법도 없다.
--   Flyway 에 넣으면 배포 시 자동 적용되고 flyway_schema_history 에 이력이 남는다.
--
-- 무엇을 넣는가
--   점수·스트릭은 0 에서 시작하고 커서는 NULL 이다.
--   구 rating 의 점수를 옮겨오지 않는 것은 의도다 — 구 3테이블은 아카이브로 보존되며,
--   레이팅 기능은 v2 부터 다시 쌓인다(전환 직후 프로필의 '역대 시즌 기록' 은 빈 목록이다).
--
--   커서가 NULL 이라는 것은 "아직 한 번도 집계하지 않았다" 는 뜻이고,
--   첫 15분 배치가 이 회원들을 현재 학기 시작 시각부터 집계한다.
--
-- data_based_at / started_at 을 CURRENT_DATE 로 두는 이유
--   streak_data 가 365 개의 '0' 이고 current_streak 이 0 이라 스트릭이 완전히 비어 있다.
--   즉 두 날짜는 아무 정보도 담고 있지 않으며, 06:00 resetDailyStatus 크론이 첫 실행에서
--   덮어쓴다. 서버(JVM) 시각과 DB 시각의 경계 차이를 따질 실익이 없다.
--
-- 멱등: WHERE NOT EXISTS 라 몇 번을 돌려도 같은 결과다.
--   신규 회원은 MemberService 가 만들어 주므로 이 백필과 겹치지 않는다.
--
-- 규모: 조사 시점 로컬 dev 사본 기준 member 343 행 → rating_v2 343 행.
--       이 규모면 잠금 시간이 무시할 만하다. 검증은 FlywayMigrationVerificationTest 시나리오 A 가
--       "rating_v2 행 수 = member 행 수" 로 매 실행마다 확인한다.

INSERT INTO rating_v2 (member_id, tier, division, total_score, daily_score,
                       streak_data, data_based_at, current_streak, started_at, stats_cursor_at)
SELECT m.member_id,
       'UNRATED',
       'DIV_3',
       0,
       0,
       repeat('0', 365),
       CURRENT_DATE,
       0,
       CURRENT_DATE,
       NULL
FROM member m
WHERE NOT EXISTS (SELECT 1
                  FROM rating_v2 r
                  WHERE r.member_id = m.member_id);
