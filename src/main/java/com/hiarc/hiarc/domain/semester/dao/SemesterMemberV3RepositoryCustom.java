package com.hiarc.hiarc.domain.semester.dao;

import com.hiarc.hiarc.domain.member.dto.request.MemberSearchRequest;
import com.hiarc.hiarc.domain.member.dto.response.MemberSearchResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SemesterMemberV3RepositoryCustom {
    Page<MemberSearchResponse> search(MemberSearchRequest request, Pageable pageable);
}
