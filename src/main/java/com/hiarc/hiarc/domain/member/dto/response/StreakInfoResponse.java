package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.rating.domain.vo.Solved;
import com.hiarc.hiarc.domain.rating.domain.vo.Streak;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StreakInfoResponse {
    private Solved solved;
    private Streak streak;
}
