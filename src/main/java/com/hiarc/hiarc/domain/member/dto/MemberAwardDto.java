package com.hiarc.hiarc.domain.member.dto;

import java.time.LocalDate;

public record MemberAwardDto(
        Long awardId, LocalDate awardDate, String organization, String awardName, String awardDetail) {}
