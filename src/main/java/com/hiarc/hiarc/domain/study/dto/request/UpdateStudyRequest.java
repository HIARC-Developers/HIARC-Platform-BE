package com.hiarc.hiarc.domain.study.dto.request;

import com.hiarc.hiarc.domain.study.domain.Difficulty;
import lombok.Getter;

@Getter
public class UpdateStudyRequest {
    private String name;
    private String lang;
    private String introduction;
    private Integer totalRound;
    private Difficulty difficulty;
}
