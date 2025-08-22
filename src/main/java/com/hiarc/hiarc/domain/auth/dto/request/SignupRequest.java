package com.hiarc.hiarc.domain.auth.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record SignupRequest(
        @NotBlank(message = "이름은 필수 항목입니다.") String name,
        @NotBlank(message = "전화번호는 필수 항목입니다.")
                @Pattern(regexp = "^010-\\d{4}-\\d{4}$", message = "전화번호 형식이 올바르지 않습니다. (010-XXXX-XXXX)")
                String phoneAddress,
        @NotBlank(message = "학번은 필수 항목입니다.") @Pattern(regexp = "^[A-Za-z]\\d{6}$", message = "학번 형식이 올바르지 않습니다.")
                String studentId,
        @NotBlank(message = "학과는 필수 항목입니다.") String department,
        @NotNull(message = "복수전공 여부는 필수 항목입니다.") Boolean isDoubleMajor,
        @NotNull(message = "학년은 필수 항목입니다.") Grade grade,
        @NotNull(message = "재학 상태는 필수 항목입니다.") AbsenceStatus absenceStatus,
        @NotBlank(message = "백준 핸들은 필수 항목입니다.") String bojHandle,

        // 설문조사 형식으로 변경된 필드들
        @NotNull(message = "프로그래밍 언어 선택은 필수 항목입니다.") List<String> languages, // 첫번째 문항: List<String> (기타 옵션 포함)
        @NotBlank(message = "언어 숙련도는 필수 항목입니다.") String languageLevel, // 두번째 문항: String (기타 옵션 포함)
        @NotNull(message = "동기 선택은 필수 항목입니다.") List<String> motivations, // 세번째 문항: List<String> (기타 옵션 포함)
        @NotBlank(message = "기대하는 활동은 필수 항목입니다.") String expectedActivity // 네번째 문항: String (기타 옵션 포함)
        ) {

    // 리스트를 컴마로 구분된 문자열로 변환하는 유틸리티 메서드
    public String getLanguagesAsString() {
        return languages != null ? String.join(", ", languages) : "";
    }

    public String getMotivationsAsString() {
        return motivations != null ? String.join(", ", motivations) : "";
    }
}
