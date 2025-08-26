package com.hiarc.hiarc.domain.semester.api;

import com.hiarc.hiarc.domain.semester.application.SemesterService;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterInfoResponse;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "학기 정보", description = "학기 정보 관련 API")
@RestController
@RequestMapping("/semesters")
@RequiredArgsConstructor
public class SemesterController {

    private final SemesterService semesterService;

    // 공개
    @Operation(summary = "모든 학기 조회", description = "모든 학기를 조회합니다.")
    @GetMapping
    public ResponseEntity<List<SemesterSimpleResponse>> getAllSemesters() {
        return ResponseEntity.ok(semesterService.getAllSemesters());
    }

    // 공개
    @Operation(summary = "현재 학기 정보 조회", description = "현재 학기, 현재 모집중인 학기 정보를 조회합니다.")
    @GetMapping("/now")
    public ResponseEntity<SemesterInfoResponse> getCurrentSemesterInfo() {
        return ResponseEntity.ok(semesterService.getCurrentSemesterInfo());
    }
}
