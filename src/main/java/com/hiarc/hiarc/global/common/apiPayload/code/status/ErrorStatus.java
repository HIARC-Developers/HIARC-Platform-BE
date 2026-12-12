package com.hiarc.hiarc.global.common.apiPayload.code.status;

import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.dto.ErrorReasonDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ErrorStatus implements BaseErrorCode {

    // 기본 응답
    INTERNAL_SERVER_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON500", "서버 에러"),
    BAD_REQUEST(HttpStatus.BAD_REQUEST, "COMMON400", "잘못된 요청입니다."),
    NOT_CORRECT_PERIOD(HttpStatus.BAD_REQUEST, "COMMON4001", "해당 기간이 아닙니다."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "COMMON403", "접근 권한이 없습니다"),

    // 인증 관련
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4001", "유효하지 않은 리프레시 토큰입니다."),
    INVALID_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4002", "유효하지 않은 액세스 토큰입니다."),
    EXPIRED_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4003", "만료된 액세스 토큰입니다."),
    EXPIRED_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4004", "만료된 리프레시 토큰입니다."),
    MALFORMED_JWT_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4005", "잘못된 형식의 JWT 토큰입니다."),
    UNSUPPORTED_JWT_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4006", "지원하지 않는 JWT 토큰입니다."),
    JWT_SIGNATURE_EXCEPTION(HttpStatus.UNAUTHORIZED, "AUTH4007", "JWT 서명이 유효하지 않습니다."),
    JWT_TOKEN_MISSING(HttpStatus.UNAUTHORIZED, "AUTH4008", "JWT 토큰이 누락되었습니다."),
    JWT_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "AUTH4009", "JWT 토큰이 유효하지 않습니다."),

    // 학회원 관련
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER4001", "학회원이 존재하지 않습니다."),
    MEMBER_EXIST(HttpStatus.CONFLICT, "MEMBER4002", "이미 존재하는 학회원입니다."),
    MEMBER_INFO_INVALID(HttpStatus.BAD_REQUEST, "MEMBER4003", "학회원 정보 형식이 잘못되었습니다."),
    MEMBER_DELETE_FAIL(HttpStatus.INTERNAL_SERVER_ERROR, "MEMBER5002", "학회원 삭제에 실패하였습니다."),
    MEMBER_CONFLICT(HttpStatus.CONFLICT, "MEMBER4006", "입력 중 일부 handle이 중복되었습니다."),
    STUDENTID_CONFLICT(HttpStatus.CONFLICT, "MEMBER4008", "학번이 중복되었습니다."),
    MEMBER_NOT_REGULAR(HttpStatus.BAD_REQUEST, "MEMBER4009", "현재 학회원이 아닙니다."),

    // 날짜 관련
    INVALID_DATE_FORMAT(HttpStatus.BAD_REQUEST, "DATE4001", "날짜 형식이 올바르지 않습니다."),
    DATE_NOT_FOUND(HttpStatus.NOT_FOUND, "DATE4002", "DATE entity가 존재하지 않습니다."),

    // enum관련
    TIER_LEVEL_INVALID(HttpStatus.BAD_REQUEST, "ENUM4001", "존재하지 않는 티어 레벨입니다."),
    TAG_INVALID(HttpStatus.NOT_FOUND, "ENUM4002", "적절하지 않은 태그 입니다."),

    // 공지 관련
    ANNOUNCEMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "ANNOUNCEMENT4001", "존재하지 않는 공지입니다"),
    TITLE_IS_NULL(HttpStatus.BAD_REQUEST, "ANNOUNCEMENT4002", "제목은 필수 입력 항목입니다"),
    DESCRIPTION_IS_NULL(HttpStatus.BAD_REQUEST, "ANNOUNCEMENT4003", "내용은 필수 입력 항목입니다"),
    STUDY_IS_NULL(HttpStatus.BAD_REQUEST, "ANNOUNCEMENT4004", "내용은 필수 입력 항목입니다"),
    ANNOUNCEMENT_TYPE_NOT_STUDY(HttpStatus.BAD_REQUEST, "ANNOUNCEMENT4005", "스터디 공지 타입만 허용됩니다."),

    // 스터디 관련
    STUDY_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4001", "존재하지 않는 스터디입니다"),
    SEMESTER_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4002", "존재하지 않는 학기입니다."),
    STUDENT_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4003", "이 스터디의 수강생이 아닙니다."),
    INSTRUCTOR_CANNOT_ATTEND(HttpStatus.BAD_REQUEST, "STUDY4004", "강사는 출석 체크 대상이 아닙니다."),
    OUT_OF_RANGE_WEEK(HttpStatus.BAD_REQUEST, "STUDY4005", "정상적인 회차가 아닙니다."),
    INVALID_ATTENDANCE_CODE(HttpStatus.BAD_REQUEST, "STUDY4006", "출석 번호가 틀렸습니다"),
    INVALID_STATUS_CHANGE(HttpStatus.BAD_REQUEST, "STUDY4007", "허용되지 않는 스터디 상태 변경입니다."),
    STUDY_NOT_RECRUITING(HttpStatus.BAD_REQUEST, "STUDY4008", "스터디 모집 진행 중이 아닙니다."),
    STUDY_NOT_MEMBER(HttpStatus.BAD_REQUEST, "STUDY4009", "학회원이 아닙니다."),
    STUDY_APPLICATION_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "STUDY4010", "스터디장이거나, 스터디에 신청한 이력이 있어 신청 불가합니다."),
    STUDY_LECTURE_NOT_ASSIGNED(HttpStatus.BAD_REQUEST, "STUDY4011", "강의가 할당되지 않았습니다."),
    STUDY_LECTURE_ALREADY_EXISTS(HttpStatus.CONFLICT, "STUDY4012", "이미 강의가 존재합니다."),
    STUDY_LECTURE_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4013", "강의가 존재하지 않습니다."),
    NO_CURRENT_LECTURE_FOR_ATTENDANCE(HttpStatus.NOT_FOUND, "STUDY4014", "현재 출석 가능한 강의가 없습니다."),
    STUDY_LECTURE_NOT_ATTENDANCE(HttpStatus.BAD_REQUEST, "STUDY4015", "현재 출석을 진행하지 않습니다."),
    STUDY_LECTURE_ASSIGNMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4016", "과제가 존재하지 않습니다."),
    STUDY_NOT_ASSIGNED(HttpStatus.BAD_REQUEST, "STUDY4017", "스터디가 할당되지 않았습니다."),
    INVALID_ATTENDANCE_CODE_INSTRUCTOR(HttpStatus.BAD_REQUEST, "STUDY4018", "출석 번호 형식이 잘못되었습니다."),
    ATTENDANCE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4019", "출석 번호가 존재하지 않습니다."),
    STUDY_START_AFTER_END(HttpStatus.NOT_FOUND, "STUDY4020", "스터디 시작일이 스터디 종료일 이후일 수 없습니다."),
    STUDY_RECRUIT_START_AFTER_END(HttpStatus.BAD_REQUEST, "STUDY4021", "스터디 모집 시작일이 모집 종료일 이후일 수 없습니다."),
    STUDY_RECRUIT_END_AFTER_STUDY_END(HttpStatus.BAD_REQUEST, "STUDY4022", "스터디 모집 종료일이 스터디 종료일 이후일 수 없습니다"),
    STUDY_NOT_IN_SEMESTER(HttpStatus.BAD_REQUEST, "STUDY4023", "스터디 진행 기간이 입력한 학기와 일치하지 않습니다."),
    NOT_APPLIED_STUDY(HttpStatus.FORBIDDEN, "STUDY4024", "이 스터디의 수강생이 아니므로 접근 불가합니다."),
    NOT_GROUP_STUDY(HttpStatus.BAD_REQUEST, "STUDY4025", "스터디가 조 형식을 지원하지 않습니다."),
    STUDY_GROUP_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4026", "스터디 조를 찾을 수 없습니다."),
    HAS_STUDY_GROUP_ALREADY(HttpStatus.BAD_REQUEST, "STUDY4027", "이미 스터디 조가 배정되어 있습니다."),
    STUDY_LECTURE_ASSIGNMENT_NOT_UPDATABLE(HttpStatus.BAD_REQUEST, "STUDY4028", "과제 수행 여부 갱신을 하였으므로 과제를 수정할 수 없습니다."),

    // 대회 관련
    AWARD_NOT_FOUND(HttpStatus.NOT_FOUND, "AWARD4001", "존재하지 않는 대회 내역입니다"),

    // 모집 관련
    RECRUITMENT_ALREADY_APPLIED(HttpStatus.CONFLICT, "RECRUITMENT4001", "이미 신청을 완료했습니다."),
    RECRUITMENT_SEMESTER_EXISTS(HttpStatus.CONFLICT, "RECRUITMENT4002", "이미 모집 중인 학기가 존재합니다."),
    RECRUITMENT_ALREADY_IN_PROGRESS(HttpStatus.CONFLICT, "RECRUITMENT4003", "이미 모집 중입니다."),
    RECRUITMENT_SEMESTER_NOT_IN_PROGRESS(HttpStatus.BAD_REQUEST, "RECRUITMENT4004", "모집 중인 학기가 아닙니다."),
    RECRUITMENT_NOT_APPLIED(HttpStatus.NOT_FOUND, "RECRUITMENT4005", "학회 신청을 하지 않았습니다."),
    RECRUITMENT_ALREADY_PROCESSED(HttpStatus.BAD_REQUEST, "RECRUITMENT4006", "이미 처리된 신청입니다."),
    RECRUITMENT_FORM_NOT_EXIST(HttpStatus.BAD_REQUEST, "RECRUITMENT4007", "모집이 생성되지 않았습니다."),
    PREVIOUS_RECRUITMENT_ERROR(HttpStatus.BAD_REQUEST, "RECRUITMENT4008", "과거 학기가 현재 모집중일 수 없습니다."),
    DUPLICATED_STATUS_CHANGE(HttpStatus.BAD_REQUEST, "RECRUITMENT4009", "현재 상태와 동일한 상태로 변경할 수 없습니다."),
    ADMIN_STATUS_CHANGE_ERROR(HttpStatus.BAD_REQUEST, "RECRUITMENT4010", "운영진의 모집 상태 변경은 불가합니다. 먼저 운영진 권한을 해제해주세요."),
    RECRUITMENT_NOT_APPROVED(HttpStatus.BAD_REQUEST, "RECRUITMENT4011", "학회원 승인되지 않았습니다."),
    EMPTY_LANGUAGE_LEVEL(HttpStatus.BAD_REQUEST, "RECRUITMENT4012", "언어 숙련도는 필수 항목입니다."),

    // 수상 관련
    AWARD_NOT_OWNER(HttpStatus.FORBIDDEN, "AWARD4002", "본인의 수상 내역이 아닙니다."),
    AWARD_OFFICIAL_CANNOT_MODIFY(HttpStatus.FORBIDDEN, "AWARD4003", "공식 수상 기록은 수정할 수 없습니다."),
    AWARD_OFFICIAL_CANNOT_DELETE(HttpStatus.FORBIDDEN, "AWARD4004", "공식 수상 기록은 삭제할 수 없습니다."),

    // 학기 관련
    SEMESTER_ALREADY_EXISTS(HttpStatus.CONFLICT, "SEMESTER4001", "이미 존재하는 학기입니다."),

    // 인증 관련 추가
    ALREADY_SERVICE_MEMBER(HttpStatus.CONFLICT, "AUTH4010", "이미 서비스 회원입니다."),
    EMAIL_DOMAIN_NOT_ALLOWED(
            HttpStatus.BAD_REQUEST, "AUTH4011", "홍익대학교 이메일(mail.hongik.ac.kr, g.hongik.ac.kr)만 사용할 수 있습니다."),
    EMAIL_VERIFICATION_CODE_NOT_FOUND(HttpStatus.BAD_REQUEST, "AUTH4012", "인증 코드가 존재하지 않거나 만료되었습니다."),
    EMAIL_VERIFICATION_CODE_MISMATCH(HttpStatus.BAD_REQUEST, "AUTH4013", "인증 코드가 일치하지 않습니다."),
    EMAIL_VERIFICATION_ATTEMPT_EXCEEDED(HttpStatus.BAD_REQUEST, "AUTH4014", "인증 시도 횟수를 초과했습니다. 코드를 다시 발급받아 주세요."),
    EMAIL_VERIFICATION_COOLDOWN(HttpStatus.TOO_MANY_REQUESTS, "AUTH4015", "잠시 후 다시 시도해 주세요."),
    EMAIL_VERIFICATION_DAILY_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "AUTH4016", "하루 인증 메일 발송 한도를 초과했습니다."),
    EMAIL_ALREADY_REGISTERED(HttpStatus.CONFLICT, "AUTH4017", "이미 다른 계정에서 사용 중인 이메일입니다."),
    EMAIL_NOT_VERIFIED(HttpStatus.BAD_REQUEST, "AUTH4018", "이메일 인증을 먼저 완료해 주세요."),
    EMAIL_SEND_FAILED(HttpStatus.INTERNAL_SERVER_ERROR, "AUTH5001", "인증 메일 발송에 실패했습니다."),
    OIDC_HANDLE_CLAIM_MISSING(HttpStatus.UNAUTHORIZED, "AUTH4019", "인증 서버에서 핸들 정보를 받지 못했습니다."),
    HANDLE_ALREADY_LINKED(HttpStatus.CONFLICT, "AUTH4020", "이미 다른 계정에 연결된 핸들입니다."),
    INVALID_TARGET_URL(HttpStatus.BAD_REQUEST, "AUTH4021", "허용되지 않은 리다이렉트 주소입니다."),

    // 관리자 관련
    ADMIN_ALREADY_EXISTS(HttpStatus.CONFLICT, "ADMIN4001", "이미 관리자인 회원입니다."),
    ADMIN_NOT_FOUND(HttpStatus.NOT_FOUND, "ADMIN4002", "관리자가 아닌 회원입니다."),
    ADMIN_START_DATE_INVALID(HttpStatus.BAD_REQUEST, "ADMIN4003", "관리자 시작일은 현재 이후일 수 없습니다."),
    MEMBER_NOT_ENROLLED_IN_SEMESTER(HttpStatus.NOT_FOUND, "ADMIN4004", "해당 학기에 등록되지 않은 회원입니다."),

    // 시간 관련
    INVALID_TIME_RANGE(HttpStatus.BAD_REQUEST, "TIME4001", "종료 시각은 시작 시각보다 이후여야 합니다."),
    INVALID_END_TIME(HttpStatus.BAD_REQUEST, "TIME4002", "종료 시각은 현재 이후여야 합니다."),
    INVALID_PERIOD(HttpStatus.BAD_REQUEST, "TIME4003", "올바르지 않은 기간 설정입니다"),

    // 파일 관련
    UNSUPPORTED_CONTENT_TYPE(HttpStatus.BAD_REQUEST, "FILE4001", "지원하지 않는 콘텐츠 타입입니다."),

    // 공통 에러 (RuntimeException 대체용)
    RECRUITMENT_APPLICANT_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON4007", "신청한 회원이 아닙니다."),
    CURRENT_SEMESTER_NOT_FOUND(HttpStatus.NOT_FOUND, "COMMON4008", "현재 진행중인 학기가 없습니다."),
    INVALID_MEMBER_INFO(HttpStatus.BAD_REQUEST, "COMMON4010", "자기소개는 42자를 초과할 수 없습니다."),
    CSV_WRITE_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "COMMON4011", "CSV 파일 작성 중 오류가 발생했습니다."),

    // Rating 도메인 에러
    RATING_NOT_FOUND(HttpStatus.NOT_FOUND, "RATING4001", "레이팅 엔티티가 존재하지 않습니다."),
    RATING_SEASON_NOT_FOUND(HttpStatus.NOT_FOUND, "RATING4002", "시즌이 존재하지 않습니다."),
    RATING_SEASON_SCORE_NOT_FOUND(HttpStatus.NOT_FOUND, "RATING4003", "시즌 점수가 존재하지 않습니다."),
    RATING_EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "RATING4004", "이벤트가 존재하지 않습니다."),
    RATING_EVENT_SCORE_NOT_FOUND(HttpStatus.NOT_FOUND, "RATING4005", "이벤트 점수가 존재하지 않습니다."),
    RATING_SEASON_START_AFTER_END(HttpStatus.BAD_REQUEST, "RATING4006", "시즌 시작일시가 종료일시 이후일 수 없습니다."),
    RATING_SEASON_NOT_IN_SEMESTER(HttpStatus.BAD_REQUEST, "RATING4007", "시즌 기간은 요청 학기 내에 포함되어야 합니다."),
    RATING_SEASON_OVERLAP(HttpStatus.BAD_REQUEST, "RATING4008", "시즌 기간은 다른 시즌 기간과 겹칠 수 없습니다."),
    RATING_EVENT_START_AFTER_END(HttpStatus.BAD_REQUEST, "RATING4009", "이벤트 시작일시가 종료일시 이후일 수 없습니다."),
    RATING_EVENT_NOT_IN_SEASON(HttpStatus.BAD_REQUEST, "RATING4010", "이벤트 기간은 요청 시즌 내에 포함되어야 합니다."),
    RATING_EVENT_OVERLAP(HttpStatus.BAD_REQUEST, "RATING4011", "이벤트 기간은 다른 이벤트 기간과 겹칠 수 없습니다."),
    RATING_SEASON_IN_PROGRESS_DATE_UNMODIFIABLE(HttpStatus.BAD_REQUEST, "RATING4012", "진행중인 시즌의 시작일시는 수정할 수 없습니다."),
    RATING_SEASON_CLOSED_DATE_UNMODIFIABLE(HttpStatus.BAD_REQUEST, "RATING4013", "종료된 시즌의 일정은 수정할 수 없습니다."),
    RATING_EVENT_IN_PROGRESS_DATE_UNMODIFIABLE(HttpStatus.BAD_REQUEST, "RATING4014", "진행중인 이벤트의 시작일시는 수정할 수 없습니다."),
    RATING_EVENT_CLOSED_DATE_UNMODIFIABLE(HttpStatus.BAD_REQUEST, "RATING4015", "종료된 이벤트의 일정은 수정할 수 없습니다."),
    RATING_SEASON_START_BEFORE_NOW(HttpStatus.BAD_REQUEST, "RATING4016", "시즌 시작일시가 현재 이전일 수 없습니다."),
    RATING_EVENT_START_BEFORE_NOW(HttpStatus.BAD_REQUEST, "RATING4017", "이벤트 시작일시가 현재 이전일 수 없습니다."),
    RATING_SEASON_END_BEFORE_NOW(HttpStatus.BAD_REQUEST, "RATING4018", "시즌 종료일시가 현재 이전일 수 없습니다."),
    RATING_EVENT_END_BEFORE_NOW(HttpStatus.BAD_REQUEST, "RATING4019", "이벤트 종료일시가 현재 이전일 수 없습니다."),
    RATING_SEASON_HAS_EVENT_OUTSIDE(HttpStatus.BAD_REQUEST, "RATING4020", "시즌 기간은 소속 이벤트 기간을 모두 포함해야 합니다."),

    // LinearSolve 파트너 API 관련
    // 외부 시스템 장애는 우리 잘못이 아니므로 502 로 노출한다. 사전 검증 실패(호출 전에 잡히는 것)만 4xx 다.
    LINEARSOLVE_TOO_MANY_HANDLES(HttpStatus.BAD_REQUEST, "LS4001", "한 번에 조회할 수 있는 핸들 수를 초과했습니다."),
    LINEARSOLVE_NOT_FOUND(HttpStatus.NOT_FOUND, "LS4041", "LinearSolve 에서 대상을 찾을 수 없습니다."),
    LINEARSOLVE_INVALID_RANGE(HttpStatus.BAD_REQUEST, "LS4221", "조회 기간이 허용 범위(최대 1일)를 벗어났습니다."),
    // 같은 422 라도 code 가 invalid_range 가 아니라 invalid_request 인 경우다(명세서 v0.5.2 §3.6).
    // 기간이 아니라 요청 형식이 거부된 것이라 "조회 기간" 메시지를 쓰면 원인을 가린다.
    LINEARSOLVE_INVALID_REQUEST(HttpStatus.BAD_REQUEST, "LS4222", "LinearSolve 가 요청 형식을 거부했습니다."),
    // 409 계열: group_title_conflict · not_partner_managed · already_in_another_team 등(명세서 v0.5.2 §3.4 · §3.6).
    // 상태가 바뀌기 전에는 같은 요청이 같은 답을 받으므로 재시도 대상이 아니다.
    LINEARSOLVE_CONFLICT(HttpStatus.CONFLICT, "LS4091", "LinearSolve 의 기존 상태와 충돌합니다."),
    LINEARSOLVE_API_ERROR(HttpStatus.BAD_GATEWAY, "LS5020", "LinearSolve 파트너 API 호출에 실패했습니다."),
    LINEARSOLVE_UNAUTHORIZED(HttpStatus.BAD_GATEWAY, "LS5021", "LinearSolve 파트너 토큰이 유효하지 않습니다."),
    LINEARSOLVE_FORBIDDEN(HttpStatus.BAD_GATEWAY, "LS5022", "LinearSolve 파트너 스코프가 부족하거나 팀 범위 밖입니다."),
    LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH(HttpStatus.BAD_GATEWAY, "LS5023", "LinearSolve 응답이 명세와 다릅니다."),
    LINEARSOLVE_RATE_LIMITED(HttpStatus.BAD_GATEWAY, "LS5029", "LinearSolve 파트너 API 레이트 리밋을 초과했습니다."),
    // 응답 본문이 파트너 오류 봉투가 아니다 — 파트너 API 가 보낸 응답이 아니라는 뜻이다.
    // 명세서 v0.5.2 §03 은 미제공 엔드포인트조차 JSON 404 봉투를 준다고 못박았으므로,
    // HTML 404 는 "대상 없음" 이 아니라 라우팅·프록시 문제다. 상태코드로 의미를 추측하지 않는다.
    LINEARSOLVE_ENDPOINT_UNAVAILABLE(
            HttpStatus.BAD_GATEWAY, "LS5024", "LinearSolve 응답이 파트너 API 형식이 아닙니다(라우팅·프록시 확인 필요)."),

    // solved.ac API v4 관련 — global/solvedac/exception 의 예외 4종이 하나씩 쓴다.
    // 404 만 그대로 흘리고, 자격 증명·장애는 우리 서버 쪽 문제라 502 로 노출한다.
    SOLVEDAC_USER_NOT_FOUND(HttpStatus.NOT_FOUND, "SOLVEDAC4041", "solved.ac 에서 사용자를 찾을 수 없습니다."),
    // 요청 한도는 기다리면 풀린다. GlobalExceptionHandler 가 Retry-After 헤더를 함께 내려 준다.
    SOLVEDAC_RATE_LIMITED(
            HttpStatus.SERVICE_UNAVAILABLE, "SOLVEDAC5031", "solved.ac 요청이 많아 잠시 처리할 수 없습니다. 잠시 후 다시 시도해 주세요."),
    SOLVEDAC_AUTH_FAILED(HttpStatus.BAD_GATEWAY, "SOLVEDAC5021", "solved.ac 클라이언트 인증에 실패했습니다."),
    SOLVEDAC_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "SOLVEDAC5020", "solved.ac API 호출에 실패했습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    @Override
    public ErrorReasonDTO getReason() {
        return new ErrorReasonDTO(false, code, message, httpStatus);
    }

    @Override
    public ErrorReasonDTO getReasonHttpStatus() {
        return new ErrorReasonDTO(false, code, message, httpStatus);
    }
}
