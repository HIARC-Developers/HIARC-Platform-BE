package com.hiarc.hiarc.domain.award.dao;

import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AwardRepositoryCustom {
    Page<AwardResponse> search(AwardSearchRequest request, Pageable pageable, Semester semester);
}
