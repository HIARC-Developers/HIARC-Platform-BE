package com.hiarc.hiarc.domain.award.dao;

import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardSearchResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AwardRepositoryCustom {
    Page<AwardSearchResponse> search(AwardSearchRequest request, Pageable pageable);
}
