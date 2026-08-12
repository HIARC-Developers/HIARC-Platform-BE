package com.hiarc.hiarc.domain.study.dto.request;

import java.util.List;

public record StudyGroupUpdateRequest(String groupName, List<String> linearSolveHandles) {}
