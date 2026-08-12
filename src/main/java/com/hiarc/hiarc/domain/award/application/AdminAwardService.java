package com.hiarc.hiarc.domain.award.application;

import com.hiarc.hiarc.domain.auth.dto.request.HandleValidationRequest;
import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.dto.WinnerDto;
import com.hiarc.hiarc.domain.award.dto.request.AdminAwardCreateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminAwardService {

    private final AwardRepository awardRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public void validateHandle(HandleValidationRequest request) {
        memberRepository
                .findByLinearSolveHandleIgnoreCase(request.linearSolveHandle())
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
    }

    @Transactional
    public void createOfficialAward(AdminAwardCreateRequest request) {
        for (WinnerDto winner : request.winners()) {
            Award award = Award.createOfficialAward(
                    request.organization(),
                    request.awardName(),
                    winner.awardDetail(),
                    request.awardDate(),
                    memberRepository
                            .findByLinearSolveHandleIgnoreCase(winner.handle())
                            .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND)));
            awardRepository.save(award);
        }
    }

    @Transactional
    public void updateAward(Long awardId, AwardCreateUpdateRequest request) {
        Award award =
                awardRepository.findById(awardId).orElseThrow(() -> new GeneralException(ErrorStatus.AWARD_NOT_FOUND));
        award.update(request.organization(), request.awardName(), request.awardDetail(), request.awardDate());
    }

    @Transactional
    public void deleteAward(Long awardId) {
        awardRepository.deleteById(awardId);
    }

    public List<AwardResponse> getAwards() {
        List<Award> awards = awardRepository.findAll();
        return awards.stream().map(AwardResponse::from).toList();
    }
}
