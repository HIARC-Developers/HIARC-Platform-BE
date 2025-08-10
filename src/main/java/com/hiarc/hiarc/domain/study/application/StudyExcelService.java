package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.study.dto.StudyMemberDto;
import com.opencsv.CSVWriter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudyExcelService {

    private final InstructorStudyService instructorStudyService;

    @Transactional(readOnly = true)
    public void downloadStudyMembers(Long studyId, HttpServletResponse response) throws IOException {
        List<StudyMemberDto> studyMemberList = instructorStudyService.findStudyMembersByStudyId(studyId);

        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=\"study_members_" + studyId + ".csv\"");

        try (CSVWriter writer =
                new CSVWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8))) {
            writer.writeNext(new String[] {
                "순번", "이름", "핸들명", "학번", "연락처", "이메일", "학과", "회차별 출석 여부", "출석 통계", "회차별 과제 완료 여부", "과제 통계"
            });

            for (int i = 0; i < studyMemberList.size(); i++) {
                StudyMemberDto member = studyMemberList.get(i);
                String[] rowData = {
                    String.valueOf(i + 1),
                    member.getMemberName(),
                    member.getBojHandle(),
                    member.getStudentId(),
                    member.getPhoneAddress(),
                    member.getEmail(),
                    member.getDepartment(),
                    member.getAttendances().stream().map(b -> b ? "O" : "X").collect(Collectors.joining("|")),
                    String.valueOf(member.getAttendanceCount()),
                    member.getAssignments().stream().map(b -> b ? "O" : "X").collect(Collectors.joining("|")),
                    String.valueOf(member.getAssignmentCount())
                };
                writer.writeNext(rowData);
            }
        }
    }
}
