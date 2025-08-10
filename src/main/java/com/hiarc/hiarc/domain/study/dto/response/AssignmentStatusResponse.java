package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AssignmentStatusResponse {
    private Long memberId;
    private String memberName;
    private Integer completedCount;
    private Integer totalCount;

    public static AssignmentStatusResponse of(Member member, Integer completedCount, Integer totalCount) {
        return AssignmentStatusResponse.builder()
                .memberId(member.getId())
                .memberName(member.getName())
                .completedCount(completedCount)
                .totalCount(totalCount)
                .build();
    }
}
