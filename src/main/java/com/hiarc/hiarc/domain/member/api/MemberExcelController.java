package com.hiarc.hiarc.domain.member.api;

import com.hiarc.hiarc.domain.member.application.MemberExcelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@Tag(name = "회원 Excel", description = "학회원 명단 Excel 다운로드 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/members/excel")
public class MemberExcelController {

    private final MemberExcelService memberExcelService;

    // ADMIN
    @Operation(summary = "학회원 전체 명단 다운로드", description = "특정 학기에 참여한 모든 학회원의 정보를 Excel 파일로 다운로드합니다.")
    @GetMapping("/download")
    public void downloadMembersBySemester(@RequestParam Long semesterId, HttpServletResponse response)
            throws IOException {
        memberExcelService.downloadMembersBySemester(semesterId, response);
    }
}
