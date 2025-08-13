package com.hiarc.hiarc.domain.auth.dto.response;

public record BojHandleValidationResponse(Boolean isAvailable, String message) {

    public static BojHandleValidationResponse success() {
        return new BojHandleValidationResponse(true, "사용 가능한 핸들입니다.");
    }

    public static BojHandleValidationResponse notFound() {
        return new BojHandleValidationResponse(false, "존재하지 않는 핸들입니다.");
    }

    public static BojHandleValidationResponse notHongik() {
        return new BojHandleValidationResponse(false, "홍익대학교 소속이 추가되지 않았습니다.");
    }

    public static BojHandleValidationResponse duplicated() {
        return new BojHandleValidationResponse(false, "중복되는 핸들입니다.");
    }
}
