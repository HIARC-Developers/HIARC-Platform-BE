package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.CommonStudyService;
import com.hiarc.hiarc.domain.study.dto.response.MyStudyInfoResponse;
import com.hiarc.hiarc.domain.study.dto.response.PublicStudyResponse;
import com.hiarc.hiarc.domain.study.dto.response.StudyDetailResponse;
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
    public ResponseEntity<MyStudyInfoResponse> getMyStudyInfo() {
        return ResponseEntity.ok(commonStudyService.getMyStudyInfo());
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
