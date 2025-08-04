package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.StudyService;
import com.hiarc.hiarc.domain.study.dto.request.AssignMentorRequest;
import com.hiarc.hiarc.domain.study.dto.request.CreateStudyRequest;
import com.hiarc.hiarc.domain.study.dto.response.AllStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyMemberListResponse;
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

    private final StudyService studyService;

    import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

    @Operation(summary = "모든 스터디 조회", description = "모든 스터디 리스트를 조회합니다.")
    @GetMapping
    public ResponseEntity<Page<AllStudyResponse>> getAllStudies(Pageable pageable) {
        return ResponseEntity.ok(studyService.getAllStudies(pageable));
    }

    @Operation(summary = "스터디 개설", description = "스터디를 개설합니다.")
    @PostMapping
    public ResponseEntity<Void> createStudy(@RequestBody CreateStudyRequest request) {
        studyService.createStudy(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "멘토 할당", description = "스터디에 멘토를 할당합니다.")
    @PostMapping("/{studyId}/mentor")
    public ResponseEntity<Void> assignMentor(@PathVariable Long studyId, @RequestBody AssignMentorRequest request) {
        studyService.assignMentor(studyId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디 선공개", description = "스터디를 선공개합니다.")
    @PatchMapping("/{studyId}/visible")
    public ResponseEntity<Void> setStudyVisible(@PathVariable Long studyId) {
        studyService.setStudyVisible(studyId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "스터디원 목록 조회", description = "스터디원 리스트를 조회합니다.")
    @GetMapping("/{studyId}/members")
    public ResponseEntity<List<StudyMemberListResponse>> getStudyMembers(@PathVariable Long studyId) {
        return ResponseEntity.ok(studyService.getStudyMembers(studyId));
    }
}
