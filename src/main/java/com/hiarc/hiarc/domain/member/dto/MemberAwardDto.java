package com.hiarc.hiarc.domain.member.dto;

import java.time.LocalDate;

public record MemberAwardDto(LocalDate date, String organization, String awardName, String awardDetail) {}
