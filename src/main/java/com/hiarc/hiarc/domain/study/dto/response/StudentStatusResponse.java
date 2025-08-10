package com.hiarc.hiarc.domain.study.dto.response;

import com.hiarc.hiarc.domain.study.domain.Student;
import com.hiarc.hiarc.domain.study.domain.Study;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class StudentStatusResponse {

    private Long memberId;
    private String memberName;
    private Integer presentCount; // 출석 횟수
    private Integer completedCount; // 과제 완료 횟수
    private Integer totalCount; // 전체 주차 수

    // Student와 Study 엔티티를 받아 DTO를 생성하는 정적 팩토리 메소드
    public static StudentStatusResponse of(Student student, Study study) {
        return StudentStatusResponse.builder()
                .memberId(student.getMember().getId())
                .memberName(student.getMember().getName())
                .presentCount(student.getAttendance().getActiveCount())
                .completedCount(student.getAssignment().getActiveCount())
                .totalCount(study.getTotalRound())
                .build();
    }
}
