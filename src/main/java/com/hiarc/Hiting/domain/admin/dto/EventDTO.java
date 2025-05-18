package com.hiarc.Hiting.domain.admin.dto;

import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class EventDTO {

    private LocalDateTime start;
    private LocalDateTime end;
    private String eventCategory;
    private String detailCategory;
}
