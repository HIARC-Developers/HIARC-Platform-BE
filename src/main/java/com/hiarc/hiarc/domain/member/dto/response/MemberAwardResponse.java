package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.award.domain.Award;
import java.util.List;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class MemberAwardResponse {

    private String name;
    private String rank;

    public static List<MemberAwardResponse> of(List<Award> awards) {
        return awards.stream()
                .map(award -> MemberAwardResponse.builder()
                        .name(award.getCompetitionName())
                        .rank(award.getAwardDetail())
                        .build())
                .collect(Collectors.toList());
    }
}
