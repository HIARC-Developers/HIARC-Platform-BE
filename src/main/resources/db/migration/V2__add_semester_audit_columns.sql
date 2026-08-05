-- Semester·SemesterMember 의 BaseEntity 상속에 따른 감사 컬럼 추가 (additive)
--
-- 컬럼명은 BaseEntity 의 물리명 기준 — created_at, last_modified_at 은 암묵 네이밍,
-- created_member_id / modified_member_id 는 @JoinColumn 명시값이다.
--
-- 넷 다 nullable 이어야 한다: JpaConfig.AuditorAwareImpl 이 비동기 리스너·스케줄러
-- 컨텍스트에서 Optional.empty() 를 반환하므로 감사자 없이 저장되는 행이 존재한다.
--
-- 개발 서버 DB 는 ddl-auto: update 로 이미 이 컬럼들을 갖고 있어 no-op 이 되어야 한다.
-- PostgreSQL 에 ADD CONSTRAINT IF NOT EXISTS 가 없어 제약은 DO 블록으로 감쌌다.

ALTER TABLE semester
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP(6),
    ADD COLUMN IF NOT EXISTS last_modified_at TIMESTAMP(6),
    ADD COLUMN IF NOT EXISTS created_member_id BIGINT,
    ADD COLUMN IF NOT EXISTS modified_member_id BIGINT;

ALTER TABLE semester_member
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP(6),
    ADD COLUMN IF NOT EXISTS last_modified_at TIMESTAMP(6),
    ADD COLUMN IF NOT EXISTS created_member_id BIGINT,
    ADD COLUMN IF NOT EXISTS modified_member_id BIGINT;

-- FK 는 이름이 아니라 "해당 컬럼에 FK 가 이미 있는가" 로 판단한다.
-- 개발 서버는 ddl-auto: update 가 만든 FK 라 이름이 해시(fk<hash>)여서
-- 이름 충돌(duplicate_object)로는 걸러지지 않고 중복 FK 가 하나 더 붙는다.
DO $$
DECLARE
    fk RECORD;
BEGIN
    FOR fk IN
        SELECT * FROM (VALUES
            ('semester',        'created_member_id',  'fk_semester_created_member'),
            ('semester',        'modified_member_id', 'fk_semester_modified_member'),
            ('semester_member', 'created_member_id',  'fk_semester_member_created_member'),
            ('semester_member', 'modified_member_id', 'fk_semester_member_modified_member')
        ) AS v(tbl, col, name)
    LOOP
        IF NOT EXISTS (
            SELECT 1
            FROM pg_constraint c
            JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = c.conkey[1]
            WHERE c.conrelid = fk.tbl::regclass
              AND c.contype = 'f'
              AND cardinality(c.conkey) = 1
              AND a.attname = fk.col
        ) THEN
            EXECUTE format(
                'ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (%I) REFERENCES member (member_id)',
                fk.tbl, fk.name, fk.col);
        END IF;
    END LOOP;
END $$;
