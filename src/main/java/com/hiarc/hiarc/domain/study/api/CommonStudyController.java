package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.CommonStudyService;
import com.hiarc.hiarc.domain.study.dto.response.*;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class CommonStudyController {

    private final CommonStudyService commonStudyService;

    @GetMapping
    public ResponseEntity<List<PublicStudyResponse>> getPublicStudy() {
        return ResponseEntity.ok(commonStudyService.getPublicStudy());
    }

    @GetMapping("/me")
    public ResponseEntity<MyStudyResponse> getMyStudyInfo(@RequestParam String semester) {
        return ResponseEntity.ok(commonStudyService.getMyStudyInfo(semester));
    }

    @GetMapping("/me/{studyId}") // ✨ 상세 정보는 여기서 한 번에 조회
    public ResponseEntity<MyStudyDetailResponse> getMyStudyDetail(@PathVariable Long studyId) {
        return ResponseEntity.ok(commonStudyService.getMyStudyDetail(studyId));
    }

    @GetMapping("/{studyId}")
    public ResponseEntity<StudyDetailResponse> getStudyDetail(@PathVariable Long studyId) {
        return ResponseEntity.ok(commonStudyService.getStudyDetail(studyId));
    }

    @PostMapping("/{studyId}/application")
    public ResponseEntity<Void> applyToStudy(@PathVariable Long studyId) {
        commonStudyService.applyToStudy(studyId);
        return ResponseEntity.ok().build();
    }
}
