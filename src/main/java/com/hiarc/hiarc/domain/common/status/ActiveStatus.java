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

    // Todo: priority 필드 생성 -> Comparing 에서 ordinal 대신 사용하도록 수정. (Enum 순서 달라져서 생기는 의도치 않은 동작 방지)
}
