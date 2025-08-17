package com.hiarc.hiarc.domain.semester.api;

import com.hiarc.hiarc.domain.semester.application.AdminSemesterService;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterCreateRequest;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterCreateResponse;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin 학기 관리", description = "운영진 학기 관리 관련 API")
@RestController
@RequestMapping("/admin/semesters")
@RequiredArgsConstructor
public class AdminSemesterController {

    private final AdminSemesterService adminSemesterService;

    @Operation(summary = "새 학기 생성", description = "새 학기를 생성합니다.")
    @PostMapping
    public ResponseEntity<SemesterCreateResponse> createSemester(@RequestBody SemesterCreateRequest request) {
        return ResponseEntity.ok(adminSemesterService.createSemester(request));
    }

    @Operation(summary = "모든 학기 조회", description = "모든 학기를 조회합니다.")
    @GetMapping
    public ResponseEntity<List<SemesterSimpleResponse>> getAllSemesters() {
        return ResponseEntity.ok(adminSemesterService.getAllSemesters());
    }
}
