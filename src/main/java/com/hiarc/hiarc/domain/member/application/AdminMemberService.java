package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminMemberService {

    private final SemesterMemberRepository semesterMemberRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public Page<MemberSearchResponse> searchMembers(MemberSearchRequest request, Pageable pageable) {
        return semesterMemberRepository.search(request, pageable);
    }

    @Transactional
    public void withdrawMember(Long memberId) {
        Member member =
                memberRepository.findById(memberId).orElseThrow(() -> new IllegalArgumentException("존재하지 않는 회원입니다."));

        // 학회원(REGULAR)인 경우에만 탈퇴 처리
        if (member.getMemberRole() != MemberRole.REGULAR) {
            throw new IllegalArgumentException("학회원이 아닌 회원은 탈퇴 처리할 수 없습니다.");
        }

        // memberRole을 ASSOCIATE로 변경 (준회원으로 전환)
        member.updateMemberRole(MemberRole.ASSOCIATE);

        // semesterMember는 그대로 유지 (삭제하지 않음)
    }
}
