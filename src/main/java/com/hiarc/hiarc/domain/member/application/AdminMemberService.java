package com.hiarc.hiarc.domain.member.application;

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

    @Transactional(readOnly = true)
    public Page<MemberSearchResponse> searchMembers(MemberSearchRequest request, Pageable pageable) {
        return semesterMemberRepository.search(request, pageable);
    }
}
