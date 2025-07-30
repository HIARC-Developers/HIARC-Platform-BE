package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.member.dto.MemberDto;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MemberExcelService {

    private final MemberService memberService; // 기존 MemberService를 활용하여 데이터를 조회합니다.

    // MemberExcelService.java

    @Transactional(readOnly = true)
    public void downloadMembersBySemester(Long semesterId, HttpServletResponse response) throws IOException {
        List<MemberDto> memberList = memberService.findMembersBySemester(semesterId);

        // 1. 응답 헤더 설정 (UTF-8 인코딩 명시)
        response.setContentType("text/csv; charset=UTF-8");
        response.setCharacterEncoding("UTF-8"); // 문자 인코딩을 명시적으로 설정
        response.setHeader("Content-Disposition", "attachment; filename=members_" + semesterId + ".csv");

        // 2. getWriter() 대신 getOutputStream()을 사용하여 BOM 추가
        try (PrintWriter writer = new PrintWriter(response.getOutputStream())) {
            // UTF-8 BOM 추가
            writer.write("\uFEFF");

            // Header
            String[] headers = {"순번", "이름", "핸들명", "학번", "연락처", "이메일", "학과", "참여 스터디", "이전 참여 학기", "현재 상태"};
            writer.println(String.join(",", headers));

            // Body
            for (int i = 0; i < memberList.size(); i++) {
                MemberDto member = memberList.get(i);
                String[] rowData = {
                    String.valueOf(i + 1),
                    escapeCsv(member.getName()),
                    escapeCsv(member.getBojHandle()),
                    escapeCsv(member.getStudentId()),
                    escapeCsv(member.getPhoneAddress()),
                    escapeCsv(member.getEmail()),
                    escapeCsv(member.getDepartment()),
                    "N/A",
                    "N/A",
                    "N/A"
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
