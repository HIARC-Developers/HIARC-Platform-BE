package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.study.application.AdminStudyService;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AdminStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin 스터디", description = "운영진 스터디 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/studies")
public class AdminStudyController {

    private final AdminStudyService adminStudyService;

    @Operation(summary = "모든 스터디 조회", description = "모든 스터디 리스트를 조회합니다. 학기 ID와 스터디 이름으로 필터링할 수 있습니다.")
    @GetMapping
    public ResponseEntity<Page<AllStudyResponse>> getAllStudies(
            @RequestParam(required = false) Long semesterId, Pageable pageable) {
        return ResponseEntity.ok(adminStudyService.getAllStudies(semesterId, pageable));
    }

    @Operation(summary = "강사 핸들명 검증", description = "조회한 멤버가 서비스 회원이 아니라면 예외가 발생합니다.")
    @PostMapping("/validate-instructor")
    public ResponseEntity<Void> validateInstructor(@RequestBody @Valid HandleValidationRequest request) {
        adminStudyService.validateInstructorHandle(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 개설", description = "스터디를 개설합니다. 해당 학기 스터디장으로 지정될 경우, 해당 학기에 자동으로 학회원으로 승급됩니다.")
    @PostMapping
    public ResponseEntity<Void> createStudy(@RequestBody @Valid CreateStudyRequest request) {
        adminStudyService.createStudy(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 개설 정보 반환", description = "스터디를 개설할때 사용한 정보를 반환합니다.")
    @GetMapping("/{studyId}")
    public ResponseEntity<AdminStudyInfoResponse> getStudyInfo(@PathVariable Long studyId) {
        return ResponseEntity.ok(adminStudyService.getStudyInfo(studyId));
    }

    @Operation(summary = "스터디원 목록 조회", description = "스터디원 리스트를 조회합니다. 이제 사용하지 않는 API입니다.")
    @GetMapping("/{studyId}/members")
    public ResponseEntity<List<StudentDetailResponse>> getStudyMembers(@PathVariable Long studyId) {
        return ResponseEntity.ok(adminStudyService.getStudyMembers(studyId));
    }

    @Operation(summary = "스터디 정보 수정", description = "운영진이 스터디의 정보를 수정합니다. 넘어온 정보만 수정에 반영합니다.")
    @PatchMapping("/{studyId}")
    public ResponseEntity<Void> updateStudyByAdmin(
            @PathVariable Long studyId, @RequestBody UpdateStudyRequest request) {
        adminStudyService.updateStudyByAdmin(studyId, request);
        return ResponseEntity.ok().build();
    }
}
