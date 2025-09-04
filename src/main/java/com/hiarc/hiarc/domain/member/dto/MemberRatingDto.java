package com.hiarc.hiarc.domain.member.dto;

import java.util.List;

public record MemberRatingDto(
        Integer seasonScore, Integer totalScore, Integer dailyScore, List<MemberRatingRecordDto> records) {}
