-- 사람을 가리키는 기존 테이블에 member_v3 참조 컬럼 추가 (#194)
--
-- 스터디, 수강생, 수상, 공지, 학기는 사람 데이터가 아니라 사람을 가리키기만 하는 콘텐츠라 새 테이블을 만들지 않는다.
-- 구 member 참조 컬럼은 그대로 두고 새 회원을 가리킬 컬럼만 더한다. #196 부터 새로 쓰는 행은 V3 컬럼을 채우고,
-- 전환 전 행은 구 컬럼만 가진 채 표시용으로 남는다.
--
--   study.instructor_v3_id                                  ← 구 instructor_id
--   student.member_v3_id                                    ← 구 member_id
--   award.member_v3_id                                      ← 구 member_id
--   award · announcement · semester 의
--     created_member_v3_id, modified_member_v3_id           ← 구 created_member_id, modified_member_id (BaseEntity 감사 컬럼)
--
-- 감사 컬럼 대상이 이 세 테이블인 이유
--   BaseEntity 를 상속하는 엔티티는 Announcement · Award · Semester · SemesterMember 넷이다. #196 에서 BaseEntity 의
--   @JoinColumn 이 *_v3_id 로 옮겨 가고, SemesterMember 는 BaseEntity 를 상속하지 않는 LegacySemesterMember 가 된다
--   (semester_member_v3 는 V17 에서 감사 컬럼을 갖고 태어난다).
--
-- 모두 nullable 이다
--   기존 행에는 V3 회원이 없다. 구 컬럼도 이미 모두 nullable 이라 손대지 않는다(additive 규칙).
--
-- student 부분 유니크 인덱스
--   (study_id, member_v3_id) WHERE member_v3_id IS NOT NULL. 한 회원이 같은 스터디에 두 번 들어가지 않게 한다.
--   구 행은 member_v3_id 가 NULL 이라 인덱스에 들어오지 않는다.
--
-- 멱등
--   컬럼은 ADD COLUMN IF NOT EXISTS 로 더한다. FK 는 V2 와 같은 방식으로 "그 컬럼에 FK 가 이미 있는가" 를 보고 붙인다.
--   ADD COLUMN IF NOT EXISTS 에 REFERENCES 를 함께 쓰지 않는 이유: PostgreSQL 은 컬럼 제약을 별도 명령으로 풀어
--   실행하므로, 컬럼이 이미 있을 때 FK 가 건너뛰어진다는 보장을 버전마다 확인해야 한다. DO 블록은 그 질문을 없앤다.

ALTER TABLE study
    ADD COLUMN IF NOT EXISTS instructor_v3_id bigint;

ALTER TABLE student
    ADD COLUMN IF NOT EXISTS member_v3_id bigint;

ALTER TABLE award
    ADD COLUMN IF NOT EXISTS member_v3_id bigint,
    ADD COLUMN IF NOT EXISTS created_member_v3_id bigint,
    ADD COLUMN IF NOT EXISTS modified_member_v3_id bigint;

ALTER TABLE announcement
    ADD COLUMN IF NOT EXISTS created_member_v3_id bigint,
    ADD COLUMN IF NOT EXISTS modified_member_v3_id bigint;

ALTER TABLE semester
    ADD COLUMN IF NOT EXISTS created_member_v3_id bigint,
    ADD COLUMN IF NOT EXISTS modified_member_v3_id bigint;

DO $$
DECLARE
    fk RECORD;
BEGIN
    FOR fk IN
        SELECT * FROM (VALUES
            ('study',        'instructor_v3_id',      'fk_study_instructor_v3'),
            ('student',      'member_v3_id',          'fk_student_member_v3'),
            ('award',        'member_v3_id',          'fk_award_member_v3'),
            ('award',        'created_member_v3_id',  'fk_award_created_member_v3'),
            ('award',        'modified_member_v3_id', 'fk_award_modified_member_v3'),
            ('announcement', 'created_member_v3_id',  'fk_announcement_created_member_v3'),
            ('announcement', 'modified_member_v3_id', 'fk_announcement_modified_member_v3'),
            ('semester',     'created_member_v3_id',  'fk_semester_created_member_v3'),
            ('semester',     'modified_member_v3_id', 'fk_semester_modified_member_v3')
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
                'ALTER TABLE %I ADD CONSTRAINT %I FOREIGN KEY (%I) REFERENCES member_v3 (member_v3_id)',
                fk.tbl, fk.name, fk.col);
        END IF;
    END LOOP;
END $$;

CREATE UNIQUE INDEX IF NOT EXISTS ux_student_study_member_v3
    ON student (study_id, member_v3_id)
    WHERE member_v3_id IS NOT NULL;
