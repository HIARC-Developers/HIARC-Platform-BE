package com.hiarc.hiarc.domain.member.domain;

import lombok.Getter;

@Getter
public enum ProgrammingLanguage {
    C_CPP("C/C++"),
    PYTHON("파이썬"),
    JAVA("자바"),
    OTHER("기타");

    private final String description;

    ProgrammingLanguage(String description) {
        this.description = description;
    }
}
