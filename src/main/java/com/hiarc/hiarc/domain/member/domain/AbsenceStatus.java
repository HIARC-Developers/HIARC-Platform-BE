package com.hiarc.hiarc.domain.member.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AbsenceStatus {
    ENROLLED("재학"),
    ON_LEAVE("휴학"),
    MILITARY_LEAVE("군휴학");

    private final String displayName;
}
