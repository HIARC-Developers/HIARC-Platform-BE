package com.hiarc.hiarc.domain.award.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.dto.request.AdminAwardUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardSearchResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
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
    public void updateAward(Long awardId, AdminAwardUpdateRequest request) {
        Award award =
                awardRepository.findById(awardId).orElseThrow(() -> new GeneralException(ErrorStatus.AWARD_NOT_FOUND));

        award.update(
                request.getCompetitionDate(),
                request.getCompetitionName(),
                request.getAwardDetail(),
                request.getAwardType(),
                request.getAwardStatus(),
                request.getOrganizer(),
                request.getPrize());
    }

    public List<AwardSearchResponse> getAwardsByMemberId(Long memberId) {
        return awardRepository.findByMemberId(memberId).stream()
                .map(AwardSearchResponse::fromEntity)
                .toList();
    }
}
