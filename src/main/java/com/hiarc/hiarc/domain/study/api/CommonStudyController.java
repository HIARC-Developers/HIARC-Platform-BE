package com.hiarc.hiarc.domain.study.api;

import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementDetailResponse;
import com.hiarc.hiarc.domain.announcement.dto.response.AnnouncementSimpleResponse;
import com.hiarc.hiarc.domain.study.application.CommonStudyService;
import com.hiarc.hiarc.domain.study.dto.response.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@Tag(name = "스터디 공통", description = "스터디 공통 관련 API")
@RestController
@RequestMapping("/studies")
@RequiredArgsConstructor
public class CommonStudyController {

    private final CommonStudyService commonStudyService;

    // 공개
    @Operation(summary = "모든 스터디 조회", description = "모든 스터디 리스트를 조회합니다. 학기 ID와 스터디 이름으로 필터링할 수 있습니다.")
    @GetMapping
    public ResponseEntity<Page<AllStudyResponse>> getAllStudies(
            @RequestParam(required = false) Long semesterId,
            @RequestParam(required = false) String studyName,
            Pageable pageable) {
        return ResponseEntity.ok(commonStudyService.getAllStudies(semesterId, studyName, pageable));
    }

    // 공개
    @Operation(
            summary = "공개 스터디 조회",
            description =
                    "이번 학기에 사용자에게 공개된 스터디 목록을 조회합니다. 로그인하지 않았다면 isEnrolled == null, 로그인했다면 수강 상태에 따라 isEnrolled가 달라집니다.")
    @GetMapping("/now")
    public ResponseEntity<List<PublicStudyResponse>> getPublicStudy() {
        return ResponseEntity.ok(commonStudyService.getPublicStudy());
    }

    // ASSOCIATE
    @Operation(summary = "내 스터디 정보 조회", description = "내가 참여한 스터디 정보를 조회합니다.")
    @PreAuthorize("hasAnyRole('ASSOCIATE', 'REGULAR', 'ADMIN')")
    @GetMapping("/me")
    public ResponseEntity<List<MyStudyResponse>> getMyStudyInfo(@RequestParam Boolean isCurrent) {
        return ResponseEntity.ok(commonStudyService.getMyStudyInfo(isCurrent));
    }

    // 공개
    @Operation(summary = "스터디 상세 정보 조회", description = "특정 스터디의 상세 정보를 조회합니다.")
    @GetMapping("/{studyId}")
    public ResponseEntity<StudyDetailResponse> getStudyDetail(@PathVariable Long studyId) {
        return ResponseEntity.ok(commonStudyService.getStudyDetail(studyId));
    }

    // REGULAR
    @Operation(summary = "스터디 신청", description = "특정 스터디에 신청합니다.")
    @PreAuthorize("hasAnyRole('REGULAR', 'ADMIN')")
    @PostMapping("/{studyId}/application")
    public ResponseEntity<Void> applyToStudy(@PathVariable Long studyId) {
        commonStudyService.applyToStudy(studyId);
        return ResponseEntity.ok().build();
    }

    // ASSOCIATE
    @Operation(summary = "스터디 강의 확인", description = "스터디에서 개설된 모든 강의를 확인합니다. 강사 또는 관리자라면, 비공개 강의도 조회 가능합니다.")
    @PreAuthorize("hasAnyRole('ASSOCIATE', 'REGULAR', 'ADMIN')")
    @GetMapping("/{studyId}/lecture")
    public ResponseEntity<List<LectureSimpleResponse>> getAllLectures(@PathVariable Long studyId) {
        return ResponseEntity.ok(commonStudyService.getAllLectures(studyId));
    }

    @Operation(summary = "스터디 커리큘럼 공개 목록 조회", description = "스터디에 공개된 강의 목록을 조회합니다.")
    @GetMapping("/{studyId}/curriculum") // ✅ 엔드포인트 이름을 다르게 설정 (예: curriculum)
    public ResponseEntity<List<CurriculumSimpleResponse>> getPublicCurriculum(@PathVariable Long studyId) {
        return ResponseEntity.ok(commonStudyService.getPublicCurriculum(studyId));
    }

    // 공개
    @Operation(
            summary = "스터디 공지 전체 조회",
            description = "스터디의 공지를 최신순으로 페이징합니다. 회차 공지는 포함하지 않습니다. 강사 또는 관리자라면, 비공개 공지도 조회 가능합니다.")
    @GetMapping("/{studyId}/announcements")
    public ResponseEntity<Page<AnnouncementSimpleResponse>> getAllStudyAnnouncements(
            @PathVariable Long studyId, Pageable pageable) {
        return ResponseEntity.ok(commonStudyService.getAllStudyAnnouncements(studyId, pageable));
    }

    // 공개
    @Operation(
            summary = "스터디 특정 공지 조회",
            description = "스터디의 공지를 조회합니다. 회차 공지는 포함하지 않습니다. 강사 또는 관리자라면, 비공개 공지도 조회 가능하며, 비공개 공지도 이웃 page 정보에 포함됩니다.")
    @GetMapping("/{studyId}/announcements/{announcementId}")
    public ResponseEntity<AnnouncementDetailResponse> getStudyAnnouncementDetail(
            @PathVariable Long studyId, @PathVariable Long announcementId) {
        return ResponseEntity.ok(commonStudyService.getStudyAnnouncementDetail(studyId, announcementId));
    }
}
