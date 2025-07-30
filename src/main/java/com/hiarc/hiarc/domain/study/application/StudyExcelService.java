package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudyExcelService {

    private final StudyService studyService;

    @Transactional(readOnly = true)
    public void downloadStudyMembers(Long studyId, HttpServletResponse response) throws IOException {
        List<StudyMemberDto> studyMemberList = studyService.findStudyMembersByStudyId(studyId);

        // 1. 응답 헤더 설정 (UTF-8 인코딩 명시)
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=study_members_" + studyId + ".csv");

        // 2. getWriter() 대신 getOutputStream()을 사용하여 BOM 추가
        try (PrintWriter writer = new PrintWriter(response.getOutputStream())) {
            // UTF-8 BOM 추가
            writer.write("\uFEFF");

            // Header
            String[] headers = {
                "순번", "이름", "핸들명", "학번", "연락처", "이메일", "학과", "회차별 출석 여부", "출석 통계", "회차별 과제 완료 여부", "과제 통계"
            };
            writer.println(String.join(",", headers));

            // Body
            for (int i = 0; i < studyMemberList.size(); i++) {
                StudyMemberDto studyMember = studyMemberList.get(i);
                String[] rowData = {
                    String.valueOf(i + 1),
                    escapeCsv(studyMember.getMemberName()),
                    escapeCsv(studyMember.getBojHandle()),
                    escapeCsv(studyMember.getStudentId()),
                    escapeCsv(studyMember.getPhoneAddress()),
                    escapeCsv(studyMember.getEmail()),
                    escapeCsv(studyMember.getDepartment()),
                    escapeCsv(studyMember.getAttendances().toString()),
                    String.valueOf(studyMember.getAttendanceCount()),
                    escapeCsv(studyMember.getAssignments().toString()),
                    String.valueOf(studyMember.getAssignmentCount())
                };
                writer.println(String.join(",", rowData));
            }
            writer.flush(); // 버퍼에 남아있는 데이터를 모두 출력
        }
    }

    private String escapeCsv(String data) {
        if (data == null) {
            return "";
        }
        // 쉼표, 큰따옴표, 줄바꿈 문자가 포함된 경우 큰따옴표로 묶고, 큰따옴표는 두 번 반복
        if (data.contains(",") || data.contains("\"") || data.contains("\n") || data.contains("\r")) {
            return "\"" + data.replace("\"", "\"\"") + "\"";
        }
        return data;
    }
}
