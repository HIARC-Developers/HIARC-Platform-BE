package com.hiarc.hiarc.domain.recruitment.api;

import com.hiarc.hiarc.domain.recruitment.application.AdminRecruitmentService;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitingMemberUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentCreateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.request.RecruitmentUpdateRequest;
import com.hiarc.hiarc.domain.recruitment.dto.response.AdminRecruitmentDetailResponse;
import com.hiarc.hiarc.domain.recruitment.dto.response.RecruitingMemberResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin 학회원 신청 관리", description = "운영진 학회원 신청 관리 관련 API")
@RestController
@RequestMapping("/admin/recruitment")
@RequiredArgsConstructor
public class AdminRecruitmentController {

    private final AdminRecruitmentService adminRecruitmentService;

    @Operation(summary = "학회원 모집 시작", description = "학회원 모집을 시작합니다.")
    @PostMapping("/{semesterId}")
    public ResponseEntity<Void> createRecruitment(
            @PathVariable Long semesterId, @RequestBody @Valid RecruitmentCreateRequest request) {
        adminRecruitmentService.createRecruitment(semesterId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "학회원 모집 정보 조회", description = "학회원 모집 기간, 모집 문구를 조회합니다.")
    @GetMapping("/{semesterId}")
    public ResponseEntity<AdminRecruitmentDetailResponse> getRecruitmentDetail(@PathVariable Long semesterId) {
        return ResponseEntity.ok(adminRecruitmentService.getRecruitmentDetail(semesterId));
    }

    @Operation(summary = "학회원 모집 정보 수정", description = "학회원 모집 기간, 모집 문구를 수정합니다. 기간 수정 시에는 항상 시작일과 종료일을 같이 보내야 합니다.")
    @PatchMapping("/{semesterId}")
    public ResponseEntity<Void> updateRecruitmentDetail(
            @PathVariable Long semesterId, @RequestBody RecruitmentUpdateRequest request) {
        adminRecruitmentService.updateRecruitment(semesterId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "학회원 신청 상태 열람", description = "학회원 신청 상태를 열람합니다.")
    @GetMapping("/{semesterId}/members")
    public ResponseEntity<Page<RecruitingMemberResponse>> getRecruitingMembers(
            @PathVariable Long semesterId, Pageable pageable) {
        return ResponseEntity.ok(adminRecruitmentService.getRecruitingMembers(semesterId, pageable));
    }

    @Operation(summary = "학회원 신청 상태 변경", description = "학회원 신청 상태를 변경합니다.")
    @PatchMapping("/{semesterId}/members/{memberId}")
    public ResponseEntity<Void> updateRecruitingMember(
            @PathVariable Long semesterId,
            @PathVariable Long memberId,
            @RequestBody @Valid RecruitingMemberUpdateRequest request) {
        adminRecruitmentService.updateRecruitingMember(semesterId, memberId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "학회원 신청자 명단 다운로드", description = "학회원 모집에서 보이는 사용자들의 세부 정보를 전부 묶어 csv 파일로 다운로드 합니다.")
    @GetMapping("/{semesterId}/applicants/download")
    public void downloadApplicants(@PathVariable Long semesterId, HttpServletResponse response) throws IOException {
        adminRecruitmentService.downloadApplicantsList(semesterId, response);
    }
}
