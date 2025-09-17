package com.hiarc.hiarc.domain.award.dto.request;

public record AwardSearchRequest(
        String organization, String awardName, String memberNameHandle, Boolean isOfficial, Long semesterId) {}
