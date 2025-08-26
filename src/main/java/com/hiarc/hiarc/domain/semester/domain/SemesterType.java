package com.hiarc.hiarc.domain.semester.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum SemesterType {
    FIRST("1학기"),
    SECOND("2학기");

    private final String value;

    public static SemesterType of(Integer month) {
        if (month >= 3 && month <= 8) return FIRST;
        else return SECOND;
    }
}
