package com.hiarc.hiarc.domain.study.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum StudyFormat {
    OFFLINE("대면"),
    ONLINE("비대면");

    private final String value;
}
