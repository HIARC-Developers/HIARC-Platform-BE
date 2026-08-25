-- 레거시 Google 회원 값에 '[GOOGLE]' 접두사 부착 (#168)
--
-- 무엇을 하나
--   oauth_provider = 'GOOGLE' 인 회원의 linear_solve_handle · email · phone_address ·
--   student_id 앞에 '[GOOGLE]' 을 붙인다. 원값은 member_legacy_google_backup 에 남긴다.
--
-- 왜 필요한가
--   기존 회원의 이행 경로는 핸들 재바인딩(MemberService.fetchOrCreateFromOidc ②) 하나뿐인데
--   매칭 축이 linear_solve_handle 뿐이다. 핸들이 NULL 인 레거시 회원은 재바인딩되지 못하고
--   새 회원 행이 생긴다(V7 조사 시점 실측: member 343건 중 핸들 보유 216건 = NULL 127건).
--   그 사람이 원래 쓰던 학교 이메일·학번을 다시 넣으면 레거시 행이 "다른 회원" 으로 잡혀
--   두 번 막힌다 — EmailVerificationService(AUTH4017), AuthService.signup(MEMBER4008).
--
--   레거시 값에 접두사를 붙이면 그 값들은 어떤 사용자 입력과도 일치하지 않게 되어
--   중복 판정 자체가 성립하지 않는다. 애플리케이션 코드에 완화 규칙을 두는 대신
--   데이터를 옮겨 같은 결과를 얻는다.
--
-- ⚠️ additive 가 아니다 — README 규칙의 의도적 예외
--   db/migration/README.md 는 "이전 이미지에서도 동작하는 additive 변경만" 을 요구한다.
--   이 파일은 기존 값을 덮어쓰므로 그 예외이며, 근거는 두 가지다.
--     · 이미지를 롤백해도 깨지지 않는다. 옛 코드가 이 값들로 하는 일은 조회뿐이고,
--       접두사가 붙은 값은 '못 찾는' 상태가 될 뿐 예외를 던지지 않는다.
--     · Flyway 는 undo 를 하지 않는다. 복구 경로는 아래 백업 테이블 + 수동 SQL 이며
--       절차는 docs/oidc-signup/OPERATIONS.md 에 있다. 백업 테이블을 지우지 말 것.
--
-- ⚠️ linear_solve_handle 을 포함하는 결정의 대가 (운영 판단으로 포함하기로 했다)
--   핸들은 '막는 축' 이 아니라 유일하게 살아 있는 이행 경로다. 접두사를 붙이면:
--     · 핸들 보유 레거시 회원의 재바인딩이 전부 실패한다. 즉 이행하는 모든 회원에게
--       회원 행이 둘 생기고, 레거시 행은 도달 불가능한 고아가 된다(Google 로그인 경로는 없다).
--       수상·과거 학기 이력·레이팅이 갈리며 복구는 수동 병합뿐이다(OPERATIONS.md §4-3).
--     · RatingBatchScheduler 가 member.linear_solve_handle 로 파트너 API 를 호출하므로
--       접두사 붙은 핸들이 15분마다 조회되어 "응답에 없는 핸들 N건" WARN 이 매 회차 쌓인다.
--       (dev 사본 실측: 진행 중 학기의 APPROVED 학회원 155명 전원이 이 경우에 해당)
--   크래시는 없다. 전부 조용한 의미 손상이다.
--
-- 유니크 제약
--   접두사가 모든 행에 동일해 상대적 유일성이 보존되므로
--   ux_member_linear_solve_handle(lower(linear_solve_handle)) 은 깨지지 않는다.
--   email · phone_address · student_id 에는 유니크가 없다(V1 baseline).
--   member 의 CHECK 제약은 enum 4종(absence_status · admin_role · grade · member_role)
--   뿐이라 값 포맷을 검사하지 않는다.
--
-- 멱등: CREATE TABLE IF NOT EXISTS · ON CONFLICT DO NOTHING · NOT LIKE 가드


-- ─────────────────────────────────────────────────────────────────────
-- 1. 원값 백업
--
--    member 로의 FK 를 의도적으로 두지 않는다 — 수동 병합에서 신규 행을 지울 때
--    백업이 함께 지워지면 안 된다. 이 테이블은 병합 대상 명단 역할도 겸한다.
--
--    ON CONFLICT DO NOTHING 이 핵심이다. 이 파일이 어떤 이유로든 다시 실행돼도
--    이미 접두사가 붙은 값이 원값을 덮어쓰지 못한다.
-- ─────────────────────────────────────────────────────────────────────

CREATE TABLE IF NOT EXISTS member_legacy_google_backup (
    member_id           BIGINT PRIMARY KEY,
    linear_solve_handle VARCHAR(255),
    email               VARCHAR(255),
    phone_address       VARCHAR(255),
    student_id          VARCHAR(255),
    backed_up_at        TIMESTAMP(6) NOT NULL DEFAULT now()
);

COMMENT ON TABLE member_legacy_google_backup IS
    'V14 접두사 부착 이전의 레거시 Google 회원 원값. 복구 및 수동 병합(OPERATIONS.md §4-3) 대상 명단. 삭제 금지.';

INSERT INTO member_legacy_google_backup (member_id, linear_solve_handle, email, phone_address, student_id)
SELECT member_id, linear_solve_handle, email, phone_address, student_id
FROM member
WHERE oauth_provider = 'GOOGLE'
ON CONFLICT (member_id) DO NOTHING;


-- ─────────────────────────────────────────────────────────────────────
-- 2. 길이 가드
--
--    네 컬럼 모두 VARCHAR(255) 이고 접두사는 8자다. 247자를 넘는 값이 있으면
--    UPDATE 가 value too long 으로 실패하는데, 그 메시지로는 어느 컬럼인지 알 수 없다.
--    먼저 세어 보고 건수를 담아 끊는다. 트랜잭션째 롤백되어 기동이 중단된다.
--    (dev 사본 실측 0건)
-- ─────────────────────────────────────────────────────────────────────

DO $$
DECLARE over_len int;
BEGIN
    SELECT count(*) INTO over_len
    FROM member
    WHERE oauth_provider = 'GOOGLE'
      AND (length(linear_solve_handle) > 247
        OR length(email) > 247
        OR length(phone_address) > 247
        OR length(student_id) > 247);

    IF over_len > 0 THEN
        RAISE EXCEPTION
            'V14: 접두사를 붙이면 varchar(255) 를 넘는 행이 %건 있다. 해당 행을 먼저 정리할 것', over_len;
    END IF;
END $$;


-- ─────────────────────────────────────────────────────────────────────
-- 3. 접두사 부착
--
--    NOT LIKE '[GOOGLE]%' 가드로 이중 부착을 막는다. LIKE 에서 '[' 는 리터럴이라
--    이스케이프가 필요 없다(SIMILAR TO · 정규식과 다르다).
--
--    NULL 은 NULL 로 남는다 — NULL NOT LIKE … 가 NULL 이라 CASE 가 ELSE 로 떨어진다.
--    '[GOOGLE]' || NULL 로 값이 사라지는 경로가 없다.
-- ─────────────────────────────────────────────────────────────────────

UPDATE member SET
    linear_solve_handle = CASE WHEN linear_solve_handle NOT LIKE '[GOOGLE]%'
                               THEN '[GOOGLE]' || linear_solve_handle ELSE linear_solve_handle END,
    email               = CASE WHEN email               NOT LIKE '[GOOGLE]%'
                               THEN '[GOOGLE]' || email               ELSE email               END,
    phone_address       = CASE WHEN phone_address       NOT LIKE '[GOOGLE]%'
                               THEN '[GOOGLE]' || phone_address       ELSE phone_address       END,
    student_id          = CASE WHEN student_id          NOT LIKE '[GOOGLE]%'
                               THEN '[GOOGLE]' || student_id          ELSE student_id          END
WHERE oauth_provider = 'GOOGLE'
  AND (linear_solve_handle NOT LIKE '[GOOGLE]%'
    OR email               NOT LIKE '[GOOGLE]%'
    OR phone_address       NOT LIKE '[GOOGLE]%'
    OR student_id          NOT LIKE '[GOOGLE]%');
