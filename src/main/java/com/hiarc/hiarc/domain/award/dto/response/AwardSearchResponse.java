package com.hiarc.hiarc.domain.award.dto.response;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AwardSearchResponse {
    private Long id;
    private String host;
    private String competition;
    private String name;
    private String prize;
}
