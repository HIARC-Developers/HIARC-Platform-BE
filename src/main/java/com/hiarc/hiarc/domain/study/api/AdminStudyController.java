package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.AdminStudyService;
import com.hiarc.hiarc.domain.study.dto.request.AssignMentorRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.request.UpdateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudentDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "운영진 스터디", description = "운영진 스터디 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/studies")
public class AdminStudyController {

    private final AdminStudyService adminStudyService;

    @Operation(summary = "모든 스터디 조회", description = "모든 스터디 리스트를 조회합니다.")
    @GetMapping
    public ResponseEntity<Page<AllStudyResponse>> getAllStudies(Pageable pageable) {
        return ResponseEntity.ok(adminStudyService.getAllStudies(pageable));
    }

    @Operation(summary = "스터디 개설", description = "스터디를 개설합니다.")
    @PostMapping
    public ResponseEntity<Void> createStudy(@RequestBody CreateStudyRequest request) {
        adminStudyService.createStudy(request);
        return ResponseEntity.ok().build();
    }

    // Todo : /validate-instructor로 바꿀시 스터디에 할당이 아니라 그냥 멘토로 만들어주는 것?
    @Operation(summary = "멘토 할당", description = "스터디에 멘토를 할당합니다.")
    @PostMapping("/{studyId}/mentor")
    public ResponseEntity<Void> assignMentor(@PathVariable Long studyId, @RequestBody AssignMentorRequest request) {
        adminStudyService.assignMentor(studyId, request);
        return ResponseEntity.ok().build();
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

    @Operation(summary = "스터디 정보 전체 수정", description = "운영진이 스터디의 모든 정보를 수정합니다.")
    @PutMapping("/{studyId}") // 전체를 교체하는 개념이므로 PUT이 더 적합할 수 있습니다.
    public ResponseEntity<Void> updateStudyByAdmin(
            @PathVariable Long studyId, @RequestBody UpdateStudyRequest request) {
        adminStudyService.updateStudyByAdmin(studyId, request);
        return ResponseEntity.ok().build();
    }
}
