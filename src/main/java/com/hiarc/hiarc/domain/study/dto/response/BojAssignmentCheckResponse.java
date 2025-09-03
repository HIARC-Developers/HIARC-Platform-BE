package com.hiarc.hiarc.domain.study.dto.response;

import java.util.Map;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class BojAssignmentCheckResponse {
    private String bojHandle;
    private Map<Integer, Boolean> requiredProblemsStatus; // 필수 문제별 해결 여부
    private int solvedPracticeProblemCount; // 해결한 연습 문제 수
    private int minPracticeProblemCount; // 통과에 필요한 최소 연습 문제 수
    private boolean allRequiredProblemsSolved; // 필수 문제 전체 해결 여부
    private boolean practiceProblemsConditionSatisfied; // 연습 문제 조건 충족 여부
    private boolean isTaskDone; // 최종 과제 통과 여부
}
