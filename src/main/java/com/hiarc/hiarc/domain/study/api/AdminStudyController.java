package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.auth.dto.request.BojHandleValidationRequest;
import com.hiarc.hiarc.domain.study.application.AdminStudyService;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AdminStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "운영진 스터디", description = "운영진 스터디 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/studies")
public class AdminStudyController {

    private final AdminStudyService adminStudyService;

    @Operation(summary = "강사 핸들명 검증", description = "조회한 멤버가 학회원이 아니라면 예외가 발생합니다.")
    @PostMapping("/validate-instructor")
    public ResponseEntity<Void> validateInstructor(@RequestBody BojHandleValidationRequest request) {
        adminStudyService.validateInstructorHandle(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 개설", description = "스터디를 개설합니다.")
    @PostMapping
    public ResponseEntity<Void> createStudy(@RequestBody CreateStudyRequest request) {
        adminStudyService.createStudy(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 개설 정보 반환", description = "스터디를 개설할때 사용한 정보를 반환합니다.")
    @GetMapping("/{studyId}")
    public ResponseEntity<AdminStudyInfoResponse> getStudyInfo(@PathVariable Long studyId) {
        return ResponseEntity.ok(adminStudyService.getStudyInfo(studyId));
    }

    @Operation(summary = "스터디 선공개", description = "스터디를 선공개합니다.")
    @PatchMapping("/{studyId}/status")
    public ResponseEntity<Void> setStudyVisible(@PathVariable Long studyId) {
        adminStudyService.setStudyVisible(studyId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디원 목록 조회", description = "스터디원 리스트를 조회합니다.")
    @GetMapping("/{studyId}/members")
    public ResponseEntity<List<StudentDetailResponse>> getStudyMembers(@PathVariable Long studyId) {
        return ResponseEntity.ok(adminStudyService.getStudyMembers(studyId));
    }

    @Operation(summary = "스터디 정보 수정", description = "운영진이 스터디의 정보를 수정합니다.")
    @PatchMapping("/{studyId}")
    public ResponseEntity<Void> updateStudyByAdmin(
            @PathVariable Long studyId, @RequestBody UpdateStudyRequest request) {
        adminStudyService.updateStudyByAdmin(studyId, request);
        return ResponseEntity.ok().build();
    }
}
