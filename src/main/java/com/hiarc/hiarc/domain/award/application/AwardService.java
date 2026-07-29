package com.hiarc.hiarc.domain.award.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import java.util.List;
import java.util.Optional;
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
    private final SemesterQueryService semesterQueryService;
    private final SemesterRepository semesterRepository;

    @Transactional(readOnly = true)
    public Page<AwardResponse> searchAwards(AwardSearchRequest request, Pageable pageable) {
        Semester semester = Optional.ofNullable(request.semesterId())
                .map(semesterId -> semesterRepository
                        .findById(semesterId)
                        .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND)))
                .orElse(null);
        return awardRepository.search(request, pageable, semester);
    }

    @Transactional
    public void createPersonalAward(AwardCreateUpdateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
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
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        List<Award> myAwards = awardRepository.findByMemberId(currentMemberId);

        return myAwards.stream().map(AwardResponse::from).toList();
    }

    @Transactional
    public void updateMyAward(Long awardId, AwardCreateUpdateRequest request) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Award award =
                awardRepository.findById(awardId).orElseThrow(() -> new GeneralException(ErrorStatus.AWARD_NOT_FOUND));

        if (!currentMember.equals(award.getMember())) {
            throw new GeneralException(ErrorStatus.AWARD_NOT_OWNER);
        }

        if (award.getIsOfficial()) throw new GeneralException(ErrorStatus.AWARD_OFFICIAL_CANNOT_MODIFY);

        award.update(request.organization(), request.awardName(), request.awardDetail(), request.awardDate());
    }

    @Transactional
    public void deleteMyAward(Long awardId) {
        Long currentMemberId =
                memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Member currentMember = memberRepository
                .findById(currentMemberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        Award award =
                awardRepository.findById(awardId).orElseThrow(() -> new GeneralException(ErrorStatus.AWARD_NOT_FOUND));

        if (!currentMember.equals(award.getMember())) {
            throw new GeneralException(ErrorStatus.AWARD_NOT_OWNER);
        }

        if (award.getIsOfficial()) throw new GeneralException(ErrorStatus.AWARD_OFFICIAL_CANNOT_DELETE);

        awardRepository.delete(award);
    }

    @Transactional(readOnly = true)
    public List<AwardResponse> getAwardsByMemberId(Long memberId) {
        return awardRepository.findByMemberId(memberId).stream()
                .map(AwardResponse::from)
                .toList();
    }
}
