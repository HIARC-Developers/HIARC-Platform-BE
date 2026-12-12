package com.hiarc.hiarc.domain.member.api;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.common.role.AdminRole;
import com.hiarc.hiarc.domain.member.application.AdminMemberService;
import com.hiarc.hiarc.domain.member.dto.request.AdminCreateRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminDeleteRequest;
import com.hiarc.hiarc.domain.member.dto.request.AdminUpdateRequest;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.AdminListResponse;
import com.hiarc.hiarc.domain.member.dto.response.InstructorListResponse;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.hiarc.hiarc.domain.semester.application.SemesterRolloverScheduler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Tag(name = "Admin 회원 관리", description = "운영진 회원 관리 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/members")
public class AdminMemberController {

    private final AdminMemberService adminMemberService;
    private final SemesterRolloverScheduler semesterRolloverScheduler;

    @Operation(summary = "학회원 검색", description = "학회원을 검색합니다. 조회 결과로 memberRole이 Assoociate이라면 학회 탈퇴한 회원입니다.")
    @GetMapping
    public ResponseEntity<Page<MemberSearchResponse>> searchMembers(MemberSearchRequest request, Pageable pageable) {
        return ResponseEntity.ok(adminMemberService.searchMembers(request, pageable));
    }

    @Operation(summary = "학회원 탈퇴", description = "학회원을 탈퇴시킵니다. memberRole이 ASSOCIATE로 변경되며, semesterMember는 유지됩니다.")
    @PostMapping("/{memberId}/withdraw")
    public ResponseEntity<Void> withdrawMember(@PathVariable Long memberId) {
        adminMemberService.withdrawMember(memberId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "관리자 목록 조회", description = "해당 학기의 관리자 목록을 조회합니다.")
    @GetMapping("/admin")
    public ResponseEntity<List<AdminListResponse>> getAdminList(@RequestParam(required = false) Long semesterId) {
        return ResponseEntity.ok(adminMemberService.getAdminList(semesterId));
    }

    @Operation(summary = "관리자 역할 목록 조회", description = "존재하는 관리자 역할을 조회합니다.")
    @GetMapping("/admin/role")
    public ResponseEntity<List<AdminRole>> getAdminRoles() {
        return ResponseEntity.ok(adminMemberService.getAdminRoles());
    }

    @Operation(summary = "관리자 생성", description = "handle명이 일치하는 Member를 관리자로 지정합니다.")
    @PostMapping("/admin")
    public ResponseEntity<Void> createAdmin(@RequestBody @Valid AdminCreateRequest request) {
        adminMemberService.createAdmin(request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "관리자 정보 수정", description = "관리자의 역할을 수정합니다.")
    @PatchMapping("/admin/{memberId}")
    public ResponseEntity<Void> updateAdmin(@PathVariable Long memberId, @RequestBody AdminUpdateRequest request) {
        adminMemberService.updateAdmin(memberId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "관리자 삭제", description = "관리자 권한을 삭제하고 일반 회원으로 변경합니다.")
    @DeleteMapping("/admin/{memberId}")
    public ResponseEntity<Void> deleteAdmin(@PathVariable Long memberId, @RequestBody AdminDeleteRequest request) {
        adminMemberService.deleteAdmin(memberId, request);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "강사 목록 조회", description = "해당 학기에 개설된 Study에 연결된 강사 목록을 조회합니다.")
    @GetMapping("/instructor")
    public ResponseEntity<List<InstructorListResponse>> getInstructorList(
            @RequestParam(required = false) Long semesterId) {
        return ResponseEntity.ok(adminMemberService.getInstructorList(semesterId));
    }

    @Operation(
            summary = "운영진 핸들명 검증",
            description =
                    "조회한 멤버가 서비스 회원이 아니라면 예외가 발생합니다. (현재 admin인지 여부는 실제로 admin 생성할때 검증하고, 여기서는 그냥 서비스 회원인지 여부만 검사합니다.)")
    @PostMapping("/validate-admin")
    public ResponseEntity<Void> validateInstructor(@RequestBody @Valid HandleValidationRequest request) {
        adminMemberService.validateAdminHandle(request);
        return ResponseEntity.ok().build();
    }

    @Operation(
            summary = "Regular 회원을 Associate로 변경",
            description = "수동으로 학기 롤오버(학기 전환 + 회원 등급 재산정)를 트리거합니다. 등급 반영은 이벤트 핸들러가 비동기로 수행하므로 수 초 지연될 수 있습니다."
                    + " (테스트용. 스케줄러 강제호출이라 로직 꼬일 수 있음)")
    @PostMapping("/update-regular-to-associate")
    public ResponseEntity<Void> updateRegularMembersToAssociate() {
        semesterRolloverScheduler.rolloverSemester();
        return ResponseEntity.ok().build();
    }
}
