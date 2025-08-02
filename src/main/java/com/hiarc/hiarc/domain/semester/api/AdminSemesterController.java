package com.hiarc.hiarc.domain.semester.api;

import com.hiarc.hiarc.domain.semester.application.AdminSemesterService;
import com.hiarc.hiarc.domain.semester.dto.request.SemesterCreateRequest;
import com.hiarc.hiarc.domain.semester.dto.response.SemesterSimpleResponse;
import io.swagger.v3.oas.annotations.Operation;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/admin/semesters")
@RequiredArgsConstructor
public class AdminSemesterController {

    private final AdminSemesterService adminSemesterService;

    @Operation(summary = "새 학기 생성", description = "새 학기를 생성합니다.")
    @PostMapping
    public ResponseEntity<Void> createSemester(@RequestBody SemesterCreateRequest request) {
        adminSemesterService.createSemester(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "모든 학기 조회", description = "모든 학기를 조회합니다.")
    @GetMapping
    public ResponseEntity<List<SemesterSimpleResponse>> getAllSemesters() {
        return ResponseEntity.ok(adminSemesterService.getAllSemesters());
    }
}
