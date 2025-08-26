package com.hiarc.hiarc.domain.study.dto.request;

public record CreateAssignmentRequest(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {}
