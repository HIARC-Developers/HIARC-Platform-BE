package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.dto.StudyGroupDto;
import java.util.List;

public record StudentStatusResponse(List<StudyGroupDto> studyGroups, List<StudentStatusSimpleResponse> aloneStudents) {}
