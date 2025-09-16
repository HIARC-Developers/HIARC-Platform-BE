package com.hiarc.hiarc.domain.rating.dto;

import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import java.util.Arrays;
import java.util.List;

public record SolvedCountDto(Integer tier, Integer solvedCount) {

    public static List<SolvedCountDto> from(Solved solved) {
        return Arrays.stream(Tier.values())
                .map(tier -> new SolvedCountDto(tier.getLevel(), solved.getSolvedCountOf(tier)))
                .toList();
    }
}
