package com.hiarc.hiarc.domain.member.domain;

import lombok.Getter;

@Getter
public enum Motivation {
    IMPROVE_ALGORITHM("알고리즘 실력 향상"),
    CODING_TEST("코딩 테스트 대비"),
    CONTEST("대회 준비"),
    FRIENDSHIP("친목"),
    OTHER("기타");

    private final String description;

    Motivation(String description) {
        this.description = description;
    }
}
