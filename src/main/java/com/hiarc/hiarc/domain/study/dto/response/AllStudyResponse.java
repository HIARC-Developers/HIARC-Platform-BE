package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Study;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AllStudyResponse {
    private Long id;
    private String name;
    private String instructor;

    public static AllStudyResponse of(Study study, String instructor) {
        return AllStudyResponse.builder()
                .id(study.getId())
                .name(study.getName())
                .instructor(instructor)
                .build();
    }
}
