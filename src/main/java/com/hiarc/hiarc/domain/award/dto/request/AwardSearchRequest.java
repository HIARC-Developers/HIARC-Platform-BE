package com.hiarc.hiarc.domain.award.dto.request;

public record AwardSearchRequest(
        String organization,
        String awardName,
        String memberName,
        String bojHandle,
        Boolean isOfficial,
        Integer awardYear) {}
