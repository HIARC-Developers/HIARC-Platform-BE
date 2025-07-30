package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class AttendanceStatusResponse {
    private Long memberId;
    private String memberName;
    private Integer presentCount;
    private Integer totalCount;

    public static AttendanceStatusResponse of(Member member, Integer presentCount, Integer totalCount) {
        return AttendanceStatusResponse.builder()
                .memberId(member.getId())
                .memberName(member.getName())
                .presentCount(presentCount)
                .totalCount(totalCount)
                .build();
    }
}
