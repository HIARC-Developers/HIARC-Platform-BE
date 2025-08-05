package com.hiarc.hiarc.domain.member.dto.response;

import com.hiarc.hiarc.domain.member.domain.AbsenceStatus;
import java.util.List;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class MemberSearchResponse {
    private Long id;
    private String name;
    private String bojHandle;
    private String studentId;
    private Long semester;
    private AbsenceStatus absenceStatus;
    private String phoneAddress;
    private String email;
    private List<String> participatedSemesters;
    private List<String> currentStudies;
}
