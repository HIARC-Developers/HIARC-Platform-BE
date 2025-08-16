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

        response.setContentType("text/csv; charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"study_members_" + studyId + ".csv\"");

        // BOM 추가 (Excel에서 한글 깨짐 방지)
        response.getOutputStream().write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

        try (CSVWriter writer =
                new CSVWriter(new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8))) {

            writer.writeNext(new String[] {
                "순번", "이름", "핸들명", "학번", "연락처", "이메일", "학과", "회차별 출석 여부", "출석 통계", "회차별 과제 완료 여부", "과제 통계"
            });

            for (int i = 0; i < studyMemberList.size(); i++) {
                StudyMemberDto member = studyMemberList.get(i);
                String[] rowData = {
                    String.valueOf(i + 1),
                    member.memberName(),
                    member.bojHandle(),
                    member.studentId(),
                    member.phoneAddress(),
                    member.email(),
                    member.department(),
                    // 회차별 출석 여부 (O/X로 표시)
                    member.attendances().stream()
                            .map(attended -> attended ? "O" : "X")
                            .collect(Collectors.joining("|")),
                    // 출석 통계 (출석 회차/전체 회차)
                    member.attendanceCount() + "/" + member.attendances().size(),
                    // 회차별 과제 완료 여부 (O/X로 표시)
                    member.assignments().stream()
                            .map(completed -> completed ? "O" : "X")
                            .collect(Collectors.joining("|")),
                    // 과제 통계 (완료 과제/전체 과제)
                    member.assignmentCount() + "/" + member.assignments().size()
                };
                writer.writeNext(rowData);
            }
        }
    }
}
