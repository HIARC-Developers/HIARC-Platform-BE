package com.hiarc.hiarc.domain.award.dto.request;

public record AwardSearchRequest(
        String organization,
        String awardName,
        String memberName,
        String handle,
        Integer awardYear,
        Boolean isOfficial) {}
