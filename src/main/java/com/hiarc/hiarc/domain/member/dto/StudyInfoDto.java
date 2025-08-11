package com.hiarc.hiarc.domain.member.dto;

import com.hiarc.hiarc.domain.study.domain.Difficulty;

public record StudyInfoDto(Long studyId, Difficulty difficulty, String studyName) {}
