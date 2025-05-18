package com.hiarc.Hiting.global.enums;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum DefaultDate {
    DEFAULT_START(LocalDateTime.of(1970, 1, 1, 0, 0, 0)),
    DEFAULT_END(LocalDateTime.of(1970, 1, 2, 0, 0, 0));

    private final LocalDateTime dateTime;
}
