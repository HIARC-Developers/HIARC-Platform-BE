package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.member.domain.Member;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StudyMemberListResponse {
    private Long id;
    private String name;
    private String email;

    public static StudyMemberListResponse of(Member member) {
        return StudyMemberListResponse.builder()
                .id(member.getId())
                .name(member.getName())
                .email(member.getEmail())
                .build();
    }
}
