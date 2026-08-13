package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;

public record StudentDetailResponse(
        Long id, String name, String linearSolveHandle, Integer attendanceCount, Integer assignmentCount) {

    public static StudentDetailResponse fromEntity(Student student) {
        return new StudentDetailResponse(
                student.getMember().getId(),
                student.getMember().getName(),
                student.getMember().getLinearSolveHandle(),
                // 3. 여기서 계산 메소드 호출
                student.getAttendance().getActiveCount(),
                student.getAssignment().getActiveCount());
    }
}
