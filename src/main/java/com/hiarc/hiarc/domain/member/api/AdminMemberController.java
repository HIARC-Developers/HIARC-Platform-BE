package com.hiarc.hiarc.domain.member.api;

import com.hiarc.hiarc.domain.member.application.AdminMemberService;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "운영진 회원 관리", description = "운영진 회원 관리 관련 API")
@RestController
@RequiredArgsConstructor
@RequestMapping("/admin/members")
public class AdminMemberController {

    private final AdminMemberService adminMemberService;

    @Operation(summary = "학회원 검색", description = "학회원을 검색합니다.")
    @GetMapping
    public ResponseEntity<Page<MemberSearchResponse>> searchMembers(MemberSearchRequest request, Pageable pageable) {
        return ResponseEntity.ok(adminMemberService.searchMembers(request, pageable));
    }
}
