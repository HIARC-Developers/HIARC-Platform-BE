package com.hiarc.hiarc.domain.auth.dto.request;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import com.hiarc.hiarc.domain.member.domain.Grade;
import com.hiarc.hiarc.domain.member.domain.LanguageLevel;
import com.hiarc.hiarc.domain.member.domain.Motivation;
import com.hiarc.hiarc.domain.member.domain.ProgrammingLanguage;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.util.ArrayList;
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

        // 🔽 새로 추가된 필드들 (비트마스킹 형태)
        @NotNull(message = "프로그래밍 언어 선택은 필수 항목입니다.") Integer languagesMask,
        @NotNull(message = "언어 실력은 필수 항목입니다.") Integer languageLevelIndex,
        @NotNull(message = "동기 선택은 필수 항목입니다.") Integer motivationsMask,
        @NotBlank(message = "기대하는 활동은 필수 항목입니다.") String expectedActivity) {
    // 비트마스크를 List로 변환하는 헬퍼 메서드들
    public List<ProgrammingLanguage> getLanguagesList() {
        List<ProgrammingLanguage> languages = new ArrayList<>();
        ProgrammingLanguage[] allLanguages = ProgrammingLanguage.values();

        for (int i = 0; i < allLanguages.length; i++) {
            if ((languagesMask & (1 << i)) != 0) {
                languages.add(allLanguages[i]);
            }
        }
        return languages;
    }

    public List<Motivation> getMotivationsList() {
        List<Motivation> motivations = new ArrayList<>();
        Motivation[] allMotivations = Motivation.values();

        for (int i = 0; i < allMotivations.length; i++) {
            if ((motivationsMask & (1 << i)) != 0) {
                motivations.add(allMotivations[i]);
            }
        }
        return motivations;
    }

    public LanguageLevel getLanguageLevel() {
        LanguageLevel[] allLevels = LanguageLevel.values();
        if (languageLevelIndex >= 0 && languageLevelIndex < allLevels.length) {
            return allLevels[languageLevelIndex];
        }
        throw new IllegalArgumentException("잘못된 언어 레벨 인덱스: " + languageLevelIndex);
    }

    // 정적 헬퍼 메서드: List에서 비트마스크 생성
    public static Integer createLanguagesMask(List<ProgrammingLanguage> languages) {
        int mask = 0;
        ProgrammingLanguage[] allLanguages = ProgrammingLanguage.values();

        for (ProgrammingLanguage language : languages) {
            for (int i = 0; i < allLanguages.length; i++) {
                if (allLanguages[i] == language) {
                    mask |= (1 << i);
                    break;
                }
            }
        }
        return mask;
    }

    public static Integer createMotivationsMask(List<Motivation> motivations) {
        int mask = 0;
        Motivation[] allMotivations = Motivation.values();

        for (Motivation motivation : motivations) {
            for (int i = 0; i < allMotivations.length; i++) {
                if (allMotivations[i] == motivation) {
                    mask |= (1 << i);
                    break;
                }
            }
        }
        return mask;
    }

    public static Integer createLanguageLevelIndex(LanguageLevel level) {
        return level.ordinal();
    }
}
