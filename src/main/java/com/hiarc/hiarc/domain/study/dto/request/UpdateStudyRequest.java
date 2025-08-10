package com.hiarc.hiarc.domain.study.dto.request;

import com.hiarc.hiarc.domain.study.domain.Difficulty;

public record UpdateStudyRequest(
        String name, String lang, String introduction, Integer totalRound, Difficulty difficulty) {}
