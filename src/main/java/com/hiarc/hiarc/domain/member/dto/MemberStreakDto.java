package com.hiarc.hiarc.domain.member.dto;

import java.time.LocalDate;
import java.util.List;

public record MemberStreakDto(LocalDate today, List<StreakDataDto> streakData) {}
