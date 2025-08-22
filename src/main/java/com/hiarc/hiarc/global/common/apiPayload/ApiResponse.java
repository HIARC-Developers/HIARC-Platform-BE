package com.hiarc.hiarc.global.common.apiPayload;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseCode;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.status.SuccessStatus;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@JsonPropertyOrder({"isSuccess", "code", "message", "data"}) // 순서 지정
public class ApiResponse<T> {

    private boolean isSuccess;
    private String code;
    private String message;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private T data;

    // 성공한 경우
    public static <T> ApiResponse<T> of(BaseCode code, T result) {
        return new ApiResponse<>(
                true,
                code.getReasonHttpStatus().code(),
                code.getReasonHttpStatus().message(),
                result);
    }

    // 성공한 경우 - 반환값 없을때
    public static <T> ApiResponse<T> onSuccess() {
        return new ApiResponse<>(
                true,
                SuccessStatus.OK.getReasonHttpStatus().code(),
                SuccessStatus.OK.getReasonHttpStatus().message(),
                null);
    }

    // 실패한 경우
    public static <T> ApiResponse<T> of(BaseErrorCode code, T result) {
        return new ApiResponse<>(
                false,
                code.getReasonHttpStatus().code(),
                code.getReasonHttpStatus().message(),
                result);
    }

    // 검증 오류 메시지를 message 필드에 담는 경우
    public static <T> ApiResponse<T> ofValidationError(BaseErrorCode code, String validationMessage) {
        return new ApiResponse<>(false, code.getReasonHttpStatus().code(), validationMessage, null);
    }

    // 검증 오류 메시지 리스트를 하나의 메시지로 합쳐서 message 필드에 담는 경우
    public static <T> ApiResponse<T> ofValidationErrors(BaseErrorCode code, List<String> validationMessages) {
        String combinedMessage = String.join("; ", validationMessages);
        return new ApiResponse<>(false, code.getReasonHttpStatus().code(), combinedMessage, null);
    }
}
