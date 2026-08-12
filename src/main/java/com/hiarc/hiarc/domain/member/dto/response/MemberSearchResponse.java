package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dto.SemesterInfoDto;
import com.hiarc.hiarc.domain.member.dto.StudyInfoDto;
import java.util.List;

public record MemberSearchResponse(
        Long id,
        String name,
        String linearSolveHandle,
        String studentId,
        String phoneAddress,
        List<StudyInfoDto> studies,
        List<SemesterInfoDto> participatedSemesters,
        MemberRole memberRole) {}
