package com.hiarc.hiarc.domain.award.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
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
    private final MemberUtil memberUtil;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public Page<AwardResponse> searchAwards(AwardSearchRequest request, Pageable pageable) {
        return awardRepository.search(request, pageable);
    }

    @Transactional
    public void createPersonalAward(AwardCreateUpdateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Award award = Award.createPersonalAward(
                request.organization(), request.awardName(), request.awardDetail(), request.awardDate(), currentMember);
        awardRepository.save(award);
    }

    @Transactional(readOnly = true)
    public List<AwardResponse> getMyAwards() {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        List<Award> myAwards = awardRepository.findByMemberId(currentMemberId);

        return myAwards.stream().map(AwardResponse::from).toList();
    }

    @Transactional
    public void updateMyAward(Long awardId, AwardCreateUpdateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Award award =
                awardRepository.findById(awardId).orElseThrow(() -> new GeneralException(ErrorStatus.AWARD_NOT_FOUND));

        if (!currentMember.equals(award.getMember())) {
            throw new RuntimeException("본인의 수상 내역이 아닙니다.");
        }

        if (award.getIsOfficial()) throw new RuntimeException("공식 수상 기록은 수정할 수 없습니다.");

        award.update(request.organization(), request.awardName(), request.awardDetail(), request.awardDate());
    }

    @Transactional
    public void deleteMyAward(Long awardId) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new RuntimeException("존재하지 않는 회원입니다."));
        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Award award =
                awardRepository.findById(awardId).orElseThrow(() -> new GeneralException(ErrorStatus.AWARD_NOT_FOUND));

        if (!currentMember.equals(award.getMember())) {
            throw new RuntimeException("본인의 수상 내역이 아닙니다.");
        }

        if (award.getIsOfficial()) throw new RuntimeException("공식 수상 기록은 삭제할 수 없습니다.");

        awardRepository.delete(award);
    }

    @Transactional(readOnly = true)
    public List<AwardResponse> getAwardsByMemberId(Long memberId) {
        return awardRepository.findByMemberId(memberId).stream()
                .map(AwardResponse::from)
                .toList();
    }
}
