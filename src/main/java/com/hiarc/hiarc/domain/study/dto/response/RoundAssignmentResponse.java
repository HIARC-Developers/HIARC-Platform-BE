package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Assignment;

public record RoundAssignmentResponse(
        String requiredProblemUrl, String practiceProblemUrl, int minProblemCount, Boolean isUpdatable) {

    public static RoundAssignmentResponse from(Assignment assignment) {
        return new RoundAssignmentResponse(
                assignment.getRequiredProblemUrl(),
                assignment.getPracticeProblemUrl(),
                assignment.getMinProblemCount(),
                assignment.isUpdatable());
    }
}
