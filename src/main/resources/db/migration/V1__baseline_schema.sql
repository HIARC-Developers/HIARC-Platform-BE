-- V1 — 베이스라인 스키마 (public 스키마 전체)
--
-- ⚠️ 출처: 이 파일은 "Flyway 도입 직전 운영 스키마" 가 아니다.
--
--   원래 계획은 2026-08-05 pre-Flyway 덤프(db/schema.sql)를 쓰는 것이었으나 그 파일과
--   같은 시점 스냅샷 DB 가 모두 소실됐다. 대신 **V7 까지 적용된 로컬 검증 DB(dev 사본)의
--   스키마를 그대로 덤프**해 이 자리에 넣었다.
--
--   그래도 성립하는 이유: V2~V7 이 전부 멱등이다.
--     V2 ADD COLUMN IF NOT EXISTS      V3 CREATE TABLE/INDEX IF NOT EXISTS
--     V4 ADD COLUMN / CREATE INDEX IF NOT EXISTS
--     V5 ADD COLUMN IF NOT EXISTS      V6 DO $$ ... IF EXISTS boj_handle
--     V7 CREATE UNIQUE INDEX IF NOT EXISTS
--   따라서 빈 DB 에서는 이 파일이 스키마 전체를 만들고 V2~V7 은 전부 no-op 으로 지나간다.
--   순서는 V1 → V2 → ... → V7 그대로 성립하며, 이후 V8+ 도 정상 적용된다.
--
-- 어디에 쓰이나
--   · 빈 DB 부트스트랩 — 재해복구, 신규 환경(staging 등), 스크래치 검증
--   · FlywayMigrationVerificationTest 의 "시나리오 B"
--
--   dev·prod 에서는 **읽히지도 않는다.** application-datasource.yml 의
--   baseline-version: 1 때문에 Flyway 가 version <= baseline 인 마이그레이션을
--   체크섬을 읽기 전에 걸러낸다(실측 확인). 그쪽엔 이미 V1 BASELINE 행이 있다.
--
-- 생성 방법 (다시 떠야 한다면)
--   docs/local-db/reset.sh && ./gradlew migrationTest      # 최신 버전까지 적용
--   docker exec local-pg pg_dump --schema-only --no-owner --no-privileges \
--     -n public --exclude-table=flyway_schema_history -U postgres -d postgres
--   그 뒤 아래 3종을 반드시 걷어낸다:
--     ① \restrict / \unrestrict  — psql 메타커맨드라 Flyway 가 파싱하지 못한다
--     ② SET ... 헤더 전부
--     ③ SELECT pg_catalog.set_config('search_path', '', false);
--        ← 이게 제일 위험하다. is_local=false 라 세션에 남아,
--          남겨 두면 뒤따르는 V2 의 unqualified ALTER TABLE semester 가 실패한다.
--   flyway_schema_history 는 --exclude-table 로 제외한다(Flyway 가 직접 관리).
--
-- 이 파일은 한 번 적용된 뒤에는 수정 금지 — 체크섬이 바뀌면 기동이 실패한다.

--
-- PostgreSQL database dump
--


-- Dumped from database version 17.10 (Debian 17.10-1.pgdg13+1)
-- Dumped by pg_dump version 17.10 (Debian 17.10-1.pgdg13+1)


--
-- Name: public; Type: SCHEMA; Schema: -; Owner: -
--

-- 새로 만든 DB 에도 public 은 이미 있다. 완전히 비어 있는 경우까지 대비해 멱등하게 둔다.
CREATE SCHEMA IF NOT EXISTS public;


--
-- Name: SCHEMA public; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON SCHEMA public IS 'standard public schema';




--
-- Name: announcement; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.announcement (
    announcement_id bigint NOT NULL,
    created_at timestamp(6) without time zone,
    last_modified_at timestamp(6) without time zone,
    announcement_type character varying(255),
    application_url character varying(255),
    end_date date,
    start_date date,
    content character varying(3000),
    is_public boolean,
    place character varying(255),
    schedule_end_at timestamp(6) without time zone,
    schedule_start_at timestamp(6) without time zone,
    title character varying(255),
    created_member_id bigint,
    modified_member_id bigint,
    lecture_id bigint,
    semester_id bigint,
    study_id bigint,
    CONSTRAINT announcement_announcement_type_check CHECK (((announcement_type)::text = ANY (ARRAY[('STUDY'::character varying)::text, ('GENERAL'::character varying)::text, ('RATING'::character varying)::text, ('EXTERNAL'::character varying)::text, ('ETC'::character varying)::text])))
);


--
-- Name: announcement_announcement_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.announcement_announcement_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: announcement_announcement_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.announcement_announcement_id_seq OWNED BY public.announcement.announcement_id;


--
-- Name: attachment; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.attachment (
    attachment_id bigint NOT NULL,
    sort_order integer,
    url character varying(255),
    announcement_id bigint
);


--
-- Name: attachment_attachment_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.attachment_attachment_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: attachment_attachment_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.attachment_attachment_id_seq OWNED BY public.attachment.attachment_id;


--
-- Name: award; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.award (
    award_id bigint NOT NULL,
    created_at timestamp(6) without time zone,
    last_modified_at timestamp(6) without time zone,
    award_date date,
    award_detail character varying(255),
    is_official boolean,
    name character varying(255),
    organization character varying(255),
    student_name character varying(255),
    created_member_id bigint,
    modified_member_id bigint,
    member_id bigint
);


--
-- Name: award_award_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.award_award_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: award_award_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.award_award_id_seq OWNED BY public.award.award_id;


--
-- Name: event; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.event (
    event_id bigint NOT NULL,
    end_date_time timestamp(6) without time zone,
    start_date_time timestamp(6) without time zone,
    description character varying(255),
    score_multiplier integer,
    season_id bigint
);


--
-- Name: event_event_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.event_event_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: event_event_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.event_event_id_seq OWNED BY public.event.event_id;


--
-- Name: event_publication; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.event_publication (
    id uuid NOT NULL,
    completion_date timestamp(6) with time zone,
    event_type text,
    listener_id text,
    publication_date timestamp(6) with time zone,
    serialized_event text,
    status text,
    completion_attempts integer DEFAULT 0,
    last_resubmission_date timestamp(6) with time zone
);


--
-- Name: event_score; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.event_score (
    event_score_id bigint NOT NULL,
    ranking integer,
    score integer,
    event_id bigint,
    rating_id bigint
);


--
-- Name: event_score_event_score_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.event_score_event_score_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: event_score_event_score_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.event_score_event_score_id_seq OWNED BY public.event_score.event_score_id;


--
-- Name: image; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.image (
    image_id bigint NOT NULL,
    resource_key character varying(255),
    sort_order integer,
    announcement_id bigint
);


--
-- Name: image_image_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.image_image_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: image_image_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.image_image_id_seq OWNED BY public.image.image_id;


--
-- Name: lecture; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.lecture (
    lecture_id bigint NOT NULL,
    is_updatable boolean,
    min_problem_count integer,
    practice_problem_url character varying(255),
    required_problem_url character varying(255),
    attendance_code character varying(255),
    attendance_deadline timestamp(6) without time zone,
    end_date_time timestamp(6) without time zone,
    start_date_time timestamp(6) without time zone,
    is_public boolean,
    round integer,
    title character varying(255),
    study_id bigint
);


--
-- Name: lecture_lecture_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.lecture_lecture_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: lecture_lecture_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.lecture_lecture_id_seq OWNED BY public.lecture.lecture_id;


--
-- Name: member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.member (
    member_id bigint NOT NULL,
    absence_status character varying(255),
    admin_role character varying(255),
    linear_solve_handle character varying(255),
    department character varying(255),
    email character varying(255),
    expected_activity character varying(500),
    grade character varying(255),
    introduction character varying(255),
    is_double_major boolean,
    is_signup_completed boolean,
    language_level character varying(100),
    languages character varying(500),
    member_role character varying(255),
    motivations character varying(500),
    name character varying(255),
    oauth_id character varying(255),
    phone_address character varying(255),
    student_id character varying(255),
    rating_id bigint,
    oauth_provider character varying(20) DEFAULT 'GOOGLE'::character varying NOT NULL,
    email_verified_at timestamp(6) without time zone,
    CONSTRAINT member_absence_status_check CHECK (((absence_status)::text = ANY (ARRAY[('ENROLLED'::character varying)::text, ('ON_LEAVE'::character varying)::text, ('MILITARY_LEAVE'::character varying)::text]))),
    CONSTRAINT member_admin_role_check CHECK (((admin_role)::text = ANY (ARRAY[('PRESIDENT'::character varying)::text, ('VICE_PRESIDENT'::character varying)::text, ('SECRETARY'::character varying)::text, ('STAFF'::character varying)::text, ('NONE'::character varying)::text]))),
    CONSTRAINT member_grade_check CHECK (((grade)::text = ANY (ARRAY[('FRESHMAN'::character varying)::text, ('SOPHOMORE'::character varying)::text, ('JUNIOR'::character varying)::text, ('SENIOR'::character varying)::text, ('OVER'::character varying)::text]))),
    CONSTRAINT member_member_role_check CHECK (((member_role)::text = ANY (ARRAY[('GUEST'::character varying)::text, ('ASSOCIATE'::character varying)::text, ('REGULAR'::character varying)::text, ('ADMIN'::character varying)::text])))
);


--
-- Name: member_member_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.member_member_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: member_member_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.member_member_id_seq OWNED BY public.member.member_id;


--
-- Name: rating; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.rating (
    rating_id bigint NOT NULL,
    daily_score integer,
    division character varying(255),
    is_solved_updatable boolean,
    is_tier_updatable boolean,
    solved_data character varying(255),
    total_solved integer,
    current_streak integer,
    data_based_at date,
    started_at date,
    streak_data character varying(365),
    tier character varying(255),
    total_score integer,
    CONSTRAINT rating_division_check CHECK (((division)::text = ANY (ARRAY[('DIV_1'::character varying)::text, ('DIV_2'::character varying)::text, ('DIV_3'::character varying)::text]))),
    CONSTRAINT rating_tier_check CHECK (((tier)::text = ANY (ARRAY[('UNRATED'::character varying)::text, ('BRONZE_5'::character varying)::text, ('BRONZE_4'::character varying)::text, ('BRONZE_3'::character varying)::text, ('BRONZE_2'::character varying)::text, ('BRONZE_1'::character varying)::text, ('SILVER_5'::character varying)::text, ('SILVER_4'::character varying)::text, ('SILVER_3'::character varying)::text, ('SILVER_2'::character varying)::text, ('SILVER_1'::character varying)::text, ('GOLD_5'::character varying)::text, ('GOLD_4'::character varying)::text, ('GOLD_3'::character varying)::text, ('GOLD_2'::character varying)::text, ('GOLD_1'::character varying)::text, ('PLATINUM_5'::character varying)::text, ('PLATINUM_4'::character varying)::text, ('PLATINUM_3'::character varying)::text, ('PLATINUM_2'::character varying)::text, ('PLATINUM_1'::character varying)::text, ('DIAMOND_5'::character varying)::text, ('DIAMOND_4'::character varying)::text, ('DIAMOND_3'::character varying)::text, ('DIAMOND_2'::character varying)::text, ('DIAMOND_1'::character varying)::text, ('RUBY_5'::character varying)::text, ('RUBY_4'::character varying)::text, ('RUBY_3'::character varying)::text, ('RUBY_2'::character varying)::text, ('RUBY_1'::character varying)::text])))
);


--
-- Name: rating_rating_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.rating_rating_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: rating_rating_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.rating_rating_id_seq OWNED BY public.rating.rating_id;


--
-- Name: season; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.season (
    season_id bigint NOT NULL,
    end_date_time timestamp(6) without time zone,
    start_date_time timestamp(6) without time zone,
    description character varying(255),
    semester_id bigint
);


--
-- Name: season_score; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.season_score (
    season_score_id bigint NOT NULL,
    division character varying(255),
    ranking integer,
    score integer,
    rating_id bigint,
    season_id bigint,
    CONSTRAINT season_score_division_check CHECK (((division)::text = ANY (ARRAY[('DIV_1'::character varying)::text, ('DIV_2'::character varying)::text, ('DIV_3'::character varying)::text])))
);


--
-- Name: season_score_season_score_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.season_score_season_score_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: season_score_season_score_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.season_score_season_score_id_seq OWNED BY public.season_score.season_score_id;


--
-- Name: season_season_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.season_season_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: season_season_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.season_season_id_seq OWNED BY public.season.season_id;


--
-- Name: semester; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.semester (
    semester_id bigint NOT NULL,
    end_date date,
    start_date date,
    general_description character varying(500),
    greeting_description character varying(500),
    military_description character varying(500),
    semester_status character varying(255),
    semester_type character varying(255),
    semester_year integer,
    created_at timestamp(6) without time zone,
    last_modified_at timestamp(6) without time zone,
    created_member_id bigint,
    modified_member_id bigint,
    CONSTRAINT semester_semester_status_check CHECK (((semester_status)::text = ANY (ARRAY[('PREPARING'::character varying)::text, ('PRE_OPEN'::character varying)::text, ('RECRUITING'::character varying)::text, ('IN_PROGRESS'::character varying)::text, ('CLOSED'::character varying)::text]))),
    CONSTRAINT semester_semester_type_check CHECK (((semester_type)::text = ANY (ARRAY[('FIRST'::character varying)::text, ('SECOND'::character varying)::text])))
);


--
-- Name: semester_member; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.semester_member (
    semester_member_id bigint NOT NULL,
    absence_status character varying(255),
    admin_role character varying(255),
    admin_started_at date,
    application_status character varying(255),
    linear_solve_handle character varying(255),
    department character varying(255),
    email character varying(255),
    grade character varying(255),
    has_approved_notification boolean,
    is_double_major boolean,
    name character varying(255),
    phone_address character varying(255),
    student_id character varying(255),
    member_id bigint,
    semester_id bigint,
    created_at timestamp(6) without time zone,
    last_modified_at timestamp(6) without time zone,
    created_member_id bigint,
    modified_member_id bigint,
    CONSTRAINT semester_member_absence_status_check CHECK (((absence_status)::text = ANY (ARRAY[('ENROLLED'::character varying)::text, ('ON_LEAVE'::character varying)::text, ('MILITARY_LEAVE'::character varying)::text]))),
    CONSTRAINT semester_member_admin_role_check CHECK (((admin_role)::text = ANY (ARRAY[('PRESIDENT'::character varying)::text, ('VICE_PRESIDENT'::character varying)::text, ('SECRETARY'::character varying)::text, ('STAFF'::character varying)::text, ('NONE'::character varying)::text]))),
    CONSTRAINT semester_member_application_status_check CHECK (((application_status)::text = ANY (ARRAY[('PENDING_APPROVAL'::character varying)::text, ('APPROVED'::character varying)::text, ('REJECTED'::character varying)::text]))),
    CONSTRAINT semester_member_grade_check CHECK (((grade)::text = ANY (ARRAY[('FRESHMAN'::character varying)::text, ('SOPHOMORE'::character varying)::text, ('JUNIOR'::character varying)::text, ('SENIOR'::character varying)::text, ('OVER'::character varying)::text])))
);


--
-- Name: semester_member_semester_member_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.semester_member_semester_member_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: semester_member_semester_member_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.semester_member_semester_member_id_seq OWNED BY public.semester_member.semester_member_id;


--
-- Name: semester_semester_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.semester_semester_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: semester_semester_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.semester_semester_id_seq OWNED BY public.semester.semester_id;


--
-- Name: student; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.student (
    study_member_id bigint NOT NULL,
    assignment_data bigint,
    attendance_data bigint,
    member_id bigint,
    study_id bigint,
    study_group_id bigint
);


--
-- Name: student_study_member_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.student_study_member_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: student_study_member_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.student_study_member_id_seq OWNED BY public.student.study_member_id;


--
-- Name: study; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.study (
    study_id bigint NOT NULL,
    study_end_date date,
    study_start_date date,
    introduction character varying(255),
    is_group_study boolean,
    is_online boolean,
    is_public boolean,
    lang character varying(255),
    name character varying(255),
    recruitment_end_date date,
    precaution character varying(255),
    recruitment_start_date date,
    raw_scheduled_day_data integer,
    start_time time(6) without time zone,
    instructor_id bigint,
    semester_id bigint
);


--
-- Name: study_group; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.study_group (
    study_group_id bigint NOT NULL,
    name character varying(255),
    study_id bigint
);


--
-- Name: study_group_study_group_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.study_group_study_group_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: study_group_study_group_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.study_group_study_group_id_seq OWNED BY public.study_group.study_group_id;


--
-- Name: study_study_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

CREATE SEQUENCE public.study_study_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;


--
-- Name: study_study_id_seq; Type: SEQUENCE OWNED BY; Schema: public; Owner: -
--

ALTER SEQUENCE public.study_study_id_seq OWNED BY public.study.study_id;


--
-- Name: announcement announcement_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement ALTER COLUMN announcement_id SET DEFAULT nextval('public.announcement_announcement_id_seq'::regclass);


--
-- Name: attachment attachment_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.attachment ALTER COLUMN attachment_id SET DEFAULT nextval('public.attachment_attachment_id_seq'::regclass);


--
-- Name: award award_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.award ALTER COLUMN award_id SET DEFAULT nextval('public.award_award_id_seq'::regclass);


--
-- Name: event event_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event ALTER COLUMN event_id SET DEFAULT nextval('public.event_event_id_seq'::regclass);


--
-- Name: event_score event_score_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event_score ALTER COLUMN event_score_id SET DEFAULT nextval('public.event_score_event_score_id_seq'::regclass);


--
-- Name: image image_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.image ALTER COLUMN image_id SET DEFAULT nextval('public.image_image_id_seq'::regclass);


--
-- Name: lecture lecture_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.lecture ALTER COLUMN lecture_id SET DEFAULT nextval('public.lecture_lecture_id_seq'::regclass);


--
-- Name: member member_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.member ALTER COLUMN member_id SET DEFAULT nextval('public.member_member_id_seq'::regclass);


--
-- Name: rating rating_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rating ALTER COLUMN rating_id SET DEFAULT nextval('public.rating_rating_id_seq'::regclass);


--
-- Name: season season_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.season ALTER COLUMN season_id SET DEFAULT nextval('public.season_season_id_seq'::regclass);


--
-- Name: season_score season_score_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.season_score ALTER COLUMN season_score_id SET DEFAULT nextval('public.season_score_season_score_id_seq'::regclass);


--
-- Name: semester semester_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester ALTER COLUMN semester_id SET DEFAULT nextval('public.semester_semester_id_seq'::regclass);


--
-- Name: semester_member semester_member_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester_member ALTER COLUMN semester_member_id SET DEFAULT nextval('public.semester_member_semester_member_id_seq'::regclass);


--
-- Name: student study_member_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.student ALTER COLUMN study_member_id SET DEFAULT nextval('public.student_study_member_id_seq'::regclass);


--
-- Name: study study_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.study ALTER COLUMN study_id SET DEFAULT nextval('public.study_study_id_seq'::regclass);


--
-- Name: study_group study_group_id; Type: DEFAULT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.study_group ALTER COLUMN study_group_id SET DEFAULT nextval('public.study_group_study_group_id_seq'::regclass);


--
-- Name: announcement announcement_lecture_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement
    ADD CONSTRAINT announcement_lecture_id_key UNIQUE (lecture_id);


--
-- Name: announcement announcement_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement
    ADD CONSTRAINT announcement_pkey PRIMARY KEY (announcement_id);


--
-- Name: attachment attachment_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.attachment
    ADD CONSTRAINT attachment_pkey PRIMARY KEY (attachment_id);


--
-- Name: award award_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.award
    ADD CONSTRAINT award_pkey PRIMARY KEY (award_id);


--
-- Name: event event_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event
    ADD CONSTRAINT event_pkey PRIMARY KEY (event_id);


--
-- Name: event_publication event_publication_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event_publication
    ADD CONSTRAINT event_publication_pkey PRIMARY KEY (id);


--
-- Name: event_score event_score_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event_score
    ADD CONSTRAINT event_score_pkey PRIMARY KEY (event_score_id);


--
-- Name: image image_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.image
    ADD CONSTRAINT image_pkey PRIMARY KEY (image_id);


--
-- Name: lecture lecture_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.lecture
    ADD CONSTRAINT lecture_pkey PRIMARY KEY (lecture_id);


--
-- Name: member member_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.member
    ADD CONSTRAINT member_pkey PRIMARY KEY (member_id);


--
-- Name: member member_rating_id_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.member
    ADD CONSTRAINT member_rating_id_key UNIQUE (rating_id);


--
-- Name: rating rating_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.rating
    ADD CONSTRAINT rating_pkey PRIMARY KEY (rating_id);


--
-- Name: season season_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.season
    ADD CONSTRAINT season_pkey PRIMARY KEY (season_id);


--
-- Name: season_score season_score_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.season_score
    ADD CONSTRAINT season_score_pkey PRIMARY KEY (season_score_id);


--
-- Name: semester_member semester_member_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester_member
    ADD CONSTRAINT semester_member_pkey PRIMARY KEY (semester_member_id);


--
-- Name: semester semester_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester
    ADD CONSTRAINT semester_pkey PRIMARY KEY (semester_id);


--
-- Name: student student_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.student
    ADD CONSTRAINT student_pkey PRIMARY KEY (study_member_id);


--
-- Name: study_group study_group_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.study_group
    ADD CONSTRAINT study_group_pkey PRIMARY KEY (study_group_id);


--
-- Name: study study_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.study
    ADD CONSTRAINT study_pkey PRIMARY KEY (study_id);


--
-- Name: ix_event_publication_completion; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX ix_event_publication_completion ON public.event_publication USING btree (completion_date);


--
-- Name: ux_member_linear_solve_handle; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX ux_member_linear_solve_handle ON public.member USING btree (lower((linear_solve_handle)::text));


--
-- Name: ux_member_oauth; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX ux_member_oauth ON public.member USING btree (oauth_provider, oauth_id);


--
-- Name: attachment fk12w0loi0ekay1jfqjjsw3362s; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.attachment
    ADD CONSTRAINT fk12w0loi0ekay1jfqjjsw3362s FOREIGN KEY (announcement_id) REFERENCES public.announcement(announcement_id);


--
-- Name: semester_member fk1lfiyyfnfny7y7f4uxwe1l98s; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester_member
    ADD CONSTRAINT fk1lfiyyfnfny7y7f4uxwe1l98s FOREIGN KEY (created_member_id) REFERENCES public.member(member_id);


--
-- Name: student fk445al81r3umky7e7wlkou8up1; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.student
    ADD CONSTRAINT fk445al81r3umky7e7wlkou8up1 FOREIGN KEY (member_id) REFERENCES public.member(member_id);


--
-- Name: semester fk57odx2efiqtwpovkfilb4x5c1; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester
    ADD CONSTRAINT fk57odx2efiqtwpovkfilb4x5c1 FOREIGN KEY (created_member_id) REFERENCES public.member(member_id);


--
-- Name: season_score fk5guma6cs0q2b2ngt3w2lkrnyk; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.season_score
    ADD CONSTRAINT fk5guma6cs0q2b2ngt3w2lkrnyk FOREIGN KEY (rating_id) REFERENCES public.rating(rating_id);


--
-- Name: event fk91w9bek57oolwabafbo4lr6bs; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event
    ADD CONSTRAINT fk91w9bek57oolwabafbo4lr6bs FOREIGN KEY (season_id) REFERENCES public.season(season_id);


--
-- Name: announcement fkavi7l3qb7ahpx0rhwstsmy6en; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement
    ADD CONSTRAINT fkavi7l3qb7ahpx0rhwstsmy6en FOREIGN KEY (semester_id) REFERENCES public.semester(semester_id);


--
-- Name: award fkbgdiajyty53fjw5yqs9rj4m22; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.award
    ADD CONSTRAINT fkbgdiajyty53fjw5yqs9rj4m22 FOREIGN KEY (modified_member_id) REFERENCES public.member(member_id);


--
-- Name: announcement fkdbgi3kol54qcyq1ro574wqk52; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement
    ADD CONSTRAINT fkdbgi3kol54qcyq1ro574wqk52 FOREIGN KEY (modified_member_id) REFERENCES public.member(member_id);


--
-- Name: image fkekaa5fi9d9ueh1ged2mgqdam8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.image
    ADD CONSTRAINT fkekaa5fi9d9ueh1ged2mgqdam8 FOREIGN KEY (announcement_id) REFERENCES public.announcement(announcement_id);


--
-- Name: student fkf7v2dqk1lpijr113vtuu0etnq; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.student
    ADD CONSTRAINT fkf7v2dqk1lpijr113vtuu0etnq FOREIGN KEY (study_group_id) REFERENCES public.study_group(study_group_id);


--
-- Name: season_score fkfwni61cco2cvfql2mg4pbmn04; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.season_score
    ADD CONSTRAINT fkfwni61cco2cvfql2mg4pbmn04 FOREIGN KEY (season_id) REFERENCES public.season(season_id);


--
-- Name: semester_member fkgqp2hyq8o4mym7ssb0llnrp92; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester_member
    ADD CONSTRAINT fkgqp2hyq8o4mym7ssb0llnrp92 FOREIGN KEY (member_id) REFERENCES public.member(member_id);


--
-- Name: semester_member fkk94huhos2kxpr213jls9k8w3j; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester_member
    ADD CONSTRAINT fkk94huhos2kxpr213jls9k8w3j FOREIGN KEY (modified_member_id) REFERENCES public.member(member_id);


--
-- Name: award fkkew62b71et9u3midpa3et68rc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.award
    ADD CONSTRAINT fkkew62b71et9u3midpa3et68rc FOREIGN KEY (member_id) REFERENCES public.member(member_id);


--
-- Name: semester_member fkky41e5kp1lqlg6hdpk2yvobgr; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester_member
    ADD CONSTRAINT fkky41e5kp1lqlg6hdpk2yvobgr FOREIGN KEY (semester_id) REFERENCES public.semester(semester_id);


--
-- Name: lecture fklbyq2rb1l97n86ap8vffj0i5e; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.lecture
    ADD CONSTRAINT fklbyq2rb1l97n86ap8vffj0i5e FOREIGN KEY (study_id) REFERENCES public.study(study_id);


--
-- Name: semester fkm78rykle2e1of89ieimoo5551; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.semester
    ADD CONSTRAINT fkm78rykle2e1of89ieimoo5551 FOREIGN KEY (modified_member_id) REFERENCES public.member(member_id);


--
-- Name: study_group fkmo1ep8ugje7gx4msawoy9s02n; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.study_group
    ADD CONSTRAINT fkmo1ep8ugje7gx4msawoy9s02n FOREIGN KEY (study_id) REFERENCES public.study(study_id);


--
-- Name: announcement fkng01fxttv1e273nm3i9t3x1kw; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement
    ADD CONSTRAINT fkng01fxttv1e273nm3i9t3x1kw FOREIGN KEY (lecture_id) REFERENCES public.lecture(lecture_id);


--
-- Name: member fkot5ssma77bf0q59prfihbsdip; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.member
    ADD CONSTRAINT fkot5ssma77bf0q59prfihbsdip FOREIGN KEY (rating_id) REFERENCES public.rating(rating_id);


--
-- Name: event_score fkoynojf6k1qxo94ojrxkm2s3mv; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event_score
    ADD CONSTRAINT fkoynojf6k1qxo94ojrxkm2s3mv FOREIGN KEY (rating_id) REFERENCES public.rating(rating_id);


--
-- Name: study fkp0nu0kei53n9mjgwqp746bjfl; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.study
    ADD CONSTRAINT fkp0nu0kei53n9mjgwqp746bjfl FOREIGN KEY (semester_id) REFERENCES public.semester(semester_id);


--
-- Name: student fkp1qlhpciqqxgymjn162ef6we2; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.student
    ADD CONSTRAINT fkp1qlhpciqqxgymjn162ef6we2 FOREIGN KEY (study_id) REFERENCES public.study(study_id);


--
-- Name: announcement fkpdir0i08ylagh2t3j0x3ipr31; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement
    ADD CONSTRAINT fkpdir0i08ylagh2t3j0x3ipr31 FOREIGN KEY (created_member_id) REFERENCES public.member(member_id);


--
-- Name: award fkq8bj88rjxcohgy7ybdixcff5o; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.award
    ADD CONSTRAINT fkq8bj88rjxcohgy7ybdixcff5o FOREIGN KEY (created_member_id) REFERENCES public.member(member_id);


--
-- Name: season fkqkyfenuuj6avhl4yorcs9usv1; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.season
    ADD CONSTRAINT fkqkyfenuuj6avhl4yorcs9usv1 FOREIGN KEY (semester_id) REFERENCES public.semester(semester_id);


--
-- Name: study fkri39b8p43hqqb5ylltb6snibb; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.study
    ADD CONSTRAINT fkri39b8p43hqqb5ylltb6snibb FOREIGN KEY (instructor_id) REFERENCES public.member(member_id);


--
-- Name: announcement fksj59kkqgrxewoxu85v3pw9ymm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.announcement
    ADD CONSTRAINT fksj59kkqgrxewoxu85v3pw9ymm FOREIGN KEY (study_id) REFERENCES public.study(study_id);


--
-- Name: event_score fkswulccp6ppdp4s38qcfl4e72; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event_score
    ADD CONSTRAINT fkswulccp6ppdp4s38qcfl4e72 FOREIGN KEY (event_id) REFERENCES public.event(event_id);


--
-- PostgreSQL database dump complete
--


