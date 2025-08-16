package com.hiarc.hiarc.domain.award.dao;

import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface AwardRepositoryCustom {
    public Page<AwardResponse> search(
            AwardSearchRequest request, Pageable pageable, LocalDate startDate, LocalDate endDate);
}
