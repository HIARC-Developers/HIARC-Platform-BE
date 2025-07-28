package com.hiarc.hiarc.domain.study.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum Difficulty {
    EASY("초급"),
    MEDIUM("중급"),
    HARD("고급");

    private final String value;
}
