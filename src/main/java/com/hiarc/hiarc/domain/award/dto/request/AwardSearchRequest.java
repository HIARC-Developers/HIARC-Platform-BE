package com.hiarc.hiarc.domain.award.dto.request;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AwardSearchRequest {
    private String host;
    private String competition;
    private String name;
}
