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
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH4001", "유효하지 않은 redis 토큰입니다."),

    // 학회원 관련
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER4001", "학회원이 존재하지 않습니다."),
    MEMBER_EXIST(HttpStatus.CONFLICT, "MEMBER4002", "이미 존재하는 학회원입니다."),
    MEMBER_INFO_INVALID(HttpStatus.BAD_REQUEST, "MEMBER4003", "학회원 정보 형식이 잘못되었습니다."),
    MEMBER_DELETE_FAIL(HttpStatus.INTERNAL_SERVER_ERROR, "MEMBER5002", "학회원 삭제에 실패하였습니다."),
    HITING_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER4004", "HITING entity가 존재하지 않습니다."),
    EVENT_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER4005", "EVENT entity가 존재하지 않습니다."),
    MEMBER_CONFLICT(HttpStatus.CONFLICT, "MEMBER4006", "입력 중 일부 handle이 중복되었습니다."),
    SEASON_NOT_FOUND(HttpStatus.NOT_FOUND, "MEMBER4007", "SEASON entity가 존재하지 않습니다."),

    // solvedAC정보 불러오기 관련
    OPEN_API_FAIL(HttpStatus.INTERNAL_SERVER_ERROR, "OPENAPI5001", "오픈 API 정보 불러오기 실패"),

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

    // 스터디 관련
    STUDY_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4001", "존재하지 않는 스터디입니다"),
    SEMESTER_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4002", "존재하지 않는 학기입니다."),
    STUDENT_NOT_FOUND(HttpStatus.NOT_FOUND, "STUDY4003", "이 스터디의 수강생이 아닙니다."),
    INSTRUCTOR_CANNOT_ATTEND(HttpStatus.BAD_REQUEST, "STUDY4004", "강사는 출석 체크 대상이 아닙니다."),
    OUT_OF_RANGE_WEEK(HttpStatus.BAD_REQUEST, "STUDY4005", "정상적인 회차가 아닙니다."),
    INVALID_ATTENDANCE_CODE(HttpStatus.BAD_REQUEST, "STUDY4006", "출석 번호가 틀렸습니다"),
    INVALID_STATUS_CHANGE(HttpStatus.BAD_REQUEST, "STUDY4007", "허용되지 않는 스터디 상태 변경입니다."),

    // 대회 관련
    AWARD_NOT_FOUND(HttpStatus.NOT_FOUND, "AWARD4001", "존재하지 않는 대회 내역입니다");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    @Override
    public ErrorReasonDTO getReason() {
        return ErrorReasonDTO.builder()
                .isSuccess(false)
                .code(code)
                .message(message)
                .build();
    }

    @Override
    public ErrorReasonDTO getReasonHttpStatus() {
        return ErrorReasonDTO.builder()
                .isSuccess(false)
                .message(message)
                .code(code)
                .httpStatus(httpStatus)
                .build();
    }
}
