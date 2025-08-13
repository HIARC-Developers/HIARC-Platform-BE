package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.study.application.CommonStudyService;
import com.hiarc.hiarc.domain.study.dto.response.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "스터디 공통", description = "스터디 공통 관련 API")
@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class CommonStudyController {

    private final CommonStudyService commonStudyService;

    @Operation(summary = "모든 스터디 조회", description = "모든 스터디 리스트를 조회합니다. 학기 ID와 스터디 이름으로 필터링할 수 있습니다.")
    @GetMapping
    public ResponseEntity<Page<AllStudyResponse>> getAllStudies(
            @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) String studyName,
            Pageable pageable) {
        return ResponseEntity.ok(commonStudyService.getAllStudies(semesterId, studyName, pageable));
    }

    @Operation(summary = "공개 스터디 조회", description = "이번 학기에 공개된 스터디 목록을 조회합니다.")
    @GetMapping("/now")
    public ResponseEntity<List<PublicStudyResponse>> getPublicStudy() {
        return ResponseEntity.ok(commonStudyService.getPublicStudy());
    }

    @Operation(summary = "내 스터디 정보 조회", description = "내가 참여한 스터디 정보를 조회합니다.")
    @GetMapping("/me")
    public ResponseEntity<MyStudyResponse> getMyStudyInfo(@RequestParam Boolean isCurrent) {
        return ResponseEntity.ok(commonStudyService.getMyStudyInfo(isCurrent));
    }

    @Operation(summary = "스터디 상세 정보 조회", description = "특정 스터디의 상세 정보를 조회합니다.")
    @GetMapping("/{studyId}")
    public ResponseEntity<StudyDetailResponse> getStudyDetail(@PathVariable Long studyId) {
        return ResponseEntity.ok(commonStudyService.getStudyDetail(studyId));
    }

    @Operation(summary = "스터디 신청", description = "특정 스터디에 신청합니다.")
    @PostMapping("/{studyId}/application")
    public ResponseEntity<Void> applyToStudy(@PathVariable Long studyId) {
        commonStudyService.applyToStudy(studyId);
        return ResponseEntity.ok().build();
    }
}
