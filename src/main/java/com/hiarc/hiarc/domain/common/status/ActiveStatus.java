package com.hiarc.hiarc.domain.common.status;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum ActiveStatus {
    PREPARING("준비중"),
    PRE_OPEN("선공개"),
    RECRUITING("모집중"),
    IN_PROGRESS("진행중"),
    CLOSED("종료");

    private final String value;
}
