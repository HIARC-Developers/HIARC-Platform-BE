package com.hiarc.Hiting.domain.admin.dto;

import java.time.LocalDateTime;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class WrapRecentEventDTO {

    private String eventCategory;
    private String detailCategory;
    private LocalDateTime eventStart;
    private LocalDateTime eventEnd;
    private List<RecentEventDTO> eventList;
}
