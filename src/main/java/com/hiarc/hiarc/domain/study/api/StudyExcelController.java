package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.StudyExcelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "스터디 Excel", description = "스터디원 명단 Excel 다운로드 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/studies/excel")
public class StudyExcelController {

    private final StudyExcelService studyExcelService;

    // REGULAR
    @Operation(summary = "스터디원 명단 다운로드", description = "특정 스터디의 스터디원 정보를 Excel 파일로 다운로드합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @GetMapping("/{studyId}/download")
    public void downloadStudyMembers(@PathVariable Long studyId, HttpServletResponse response) throws IOException {
        studyExcelService.downloadStudyMembers(studyId, response);
    }
}
