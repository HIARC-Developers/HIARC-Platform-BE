package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class HomeworkStatusResponse {
    private Long memberId;
    private String memberName;
    private Integer completedCount;
    private Integer totalCount;

    public static HomeworkStatusResponse of(Member member, Integer completedCount, Integer totalCount) {
        return HomeworkStatusResponse.builder()
                .memberId(member.getId())
                .memberName(member.getName())
                .completedCount(completedCount)
                .totalCount(totalCount)
                .build();
    }
}
