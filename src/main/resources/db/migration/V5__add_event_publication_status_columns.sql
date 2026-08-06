-- Spring Modulith 2.0 의 이벤트 레지스트리 컬럼 추가 (additive)
--
-- Modulith 2.0 에서 라이브러리 엔티티
-- (org.springframework.modulith.events.jpa.updating.DefaultJpaEventPublication)
-- 에 필드 3개가 추가됐다. dev/prod 는 ddl-auto: validate 라 이 컬럼이 없으면
-- Hibernate 스키마 검증이 실패하고 기동이 중단된다.
--
-- 이 마이그레이션은 Modulith 1.3(현재 코드)에서도 무해하다 — 여분 컬럼은
-- validate 가 문제삼지 않는다. 따라서 코드 배포보다 먼저 적용해 두어야 하고,
-- 롤백으로 이전 이미지로 되돌려도 계속 동작한다(README 의 additive-only 규칙).

-- status: @Enumerated(EnumType.STRING) EventPublication.Status
--   PUBLISHED | PROCESSING | COMPLETED | FAILED | RESUBMITTED
-- 문자열 컬럼은 V3 와 동일하게 TEXT 로 만든다. validate 는 길이를 검사하지 않는다.
ALTER TABLE event_publication
    ADD COLUMN IF NOT EXISTS status TEXT;

-- completion_attempts: primitive int 필드다. 기존 행이 NULL 이면 읽을 때 문제가 되므로
-- DEFAULT 0 을 주고 아래에서 백필한다.
ALTER TABLE event_publication
    ADD COLUMN IF NOT EXISTS completion_attempts INT DEFAULT 0;

-- last_resubmission_date: 재발행 시각. nullable.
ALTER TABLE event_publication
    ADD COLUMN IF NOT EXISTS last_resubmission_date TIMESTAMP(6) WITH TIME ZONE;

-- 기존 행 백필 (DEFAULT 는 신규 행에만 적용되므로 명시적으로 채운다).
UPDATE event_publication
SET completion_attempts = 0
WHERE completion_attempts IS NULL;

-- status 백필.
-- Modulith 의 "미완료 발행" 조회는 completion_date IS NULL 기준이라 EventRetryManager 의
-- 재시도 동작은 status 가 NULL 이어도 영향받지 않는다. 다만 완료 이력 조회는
-- status = COMPLETED 를 함께 보므로, 이미 완료된 행이 이력에서 사라지지 않도록 채워 준다.
UPDATE event_publication
SET status = CASE
                 WHEN completion_date IS NOT NULL THEN 'COMPLETED'
                 ELSE 'PUBLISHED'
    END
WHERE status IS NULL;

-- 참고: completion-mode 가 update 라 완료 행이 삭제되지 않으므로
-- event_publication_archive 테이블(archive 모드 전용)은 필요하지 않다.
