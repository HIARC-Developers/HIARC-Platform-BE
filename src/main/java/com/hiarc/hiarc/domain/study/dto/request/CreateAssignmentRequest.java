package com.hiarc.hiarc.domain.study.dto.request;

// Todo: Url 형식 RegExp
public record CreateAssignmentRequest(String requiredProblemUrl, String practiceProblemUrl, int minProblemCount) {}
