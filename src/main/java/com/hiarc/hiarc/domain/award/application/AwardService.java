package com.hiarc.hiarc.domain.award.application;

import com.hiarc.hiarc.domain.award.dao.AwardRepository;
import com.hiarc.hiarc.domain.award.domain.Award;
import com.hiarc.hiarc.domain.award.dto.request.AwardCreateUpdateRequest;
import com.hiarc.hiarc.domain.award.dto.request.AwardSearchRequest;
import com.hiarc.hiarc.domain.award.dto.response.AwardResponse;
import com.hiarc.hiarc.domain.common.vo.time.DateRange;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.global.util.SemesterUtil;
import java.time.LocalDate;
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
    private final SemesterUtil semesterUtil;

    @Transactional(readOnly = true)
    public Page<AwardResponse> searchAwards(AwardSearchRequest request, Pageable pageable) {
        LocalDate startDate = null;
        LocalDate endDate = null;

        // ▼▼▼ [추가] 학기 정보를 날짜 범위로 변환하는 로직 ▼▼▼
        if (request.semesterYear() != null && request.semesterType() != null) {
            // 이 로직을 담당할 SemesterUtil 또는 별도의 서비스가 필요합니다.
            DateRange semesterDateRange =
                    semesterUtil.getDateRangeByYearAndType(request.semesterYear(), request.semesterType());
            startDate = semesterDateRange.getStartDate();
            endDate = semesterDateRange.getEndDate();
        }

        // Repository의 search 메소드에 DTO와 함께 날짜 범위를 전달합니다.
        return awardRepository.search(request, pageable, startDate, endDate);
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
