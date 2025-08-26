package com.hiarc.hiarc.global.solvedac.dto.response;

public record OrganizationResponse(
        Integer organizationId,
        String name,
        String type,
        Integer rating,
        Integer userCount,
        Integer voteCount,
        Integer solvedCount,
        String color) {}
