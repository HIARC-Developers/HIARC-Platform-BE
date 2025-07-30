package com.hiarc.hiarc.domain.study.dto;

import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class StudyMemberDto {
    private String memberName;
    private String bojHandle;
    private String studentId;
    private String phoneAddress;
    private String email;
    private String department;
    private List<Boolean> attendances; // 회차별 출석 여부
    private int attendanceCount; // 출석 통계
    private List<Boolean> assignments; // 회차별 과제 완료 여부
    private int assignmentCount; // 과제 통계
    // 필요한 추가 필드 정의
}
