package com.hiarc.hiarc.domain.award.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardSearchResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AwardService {

    private final AwardRepository awardRepository;

    @Transactional(readOnly = true)
    public Page<AwardSearchResponse> searchAwards(AwardSearchRequest request, Pageable pageable) {
        return awardRepository.search(request, pageable);
    }

    @Transactional
    public List<AwardSearchResponse> getAwardsByMemberId(Long memberId) {

        return awardRepository.findByMemberId(memberId).stream()
                .map(AwardSearchResponse::fromEntity)
                .toList();
    }
}
