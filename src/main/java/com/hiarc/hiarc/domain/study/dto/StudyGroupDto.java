package com.hiarc.hiarc.domain.study.dto;

import com.hiarc.hiarc.domain.study.dto.response.StudentStatusSimpleResponse;
import java.util.List;

public record StudyGroupDto(Long groupId, String groupName, List<StudentStatusSimpleResponse> students) {}
