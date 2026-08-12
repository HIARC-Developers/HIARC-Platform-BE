package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.domain.rating.application.support.RatingUpdateWaitingQueue;
import com.hiarc.hiarc.domain.rating.dao.RatingRepository;
import com.hiarc.hiarc.domain.rating.domain.Rating;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.solvedac.SolvedAcService;
import com.hiarc.hiarc.global.solvedac.dto.SolvedProblemDto;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class RatingSchedulerService {

    private final RatingUpdateWaitingQueue queue;
    private final SolvedAcService solvedAcService;
    private final RatingScoreService ratingScoreService;
    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberRepository semesterMemberRepository;
    private final RatingRepository ratingRepository;

    // Todo: 학기 전환 기간때는 기존, 신규 학회원들 모두 fill 해야 함. 그래야 스트릭 안끊김.
    @Scheduled(cron = "0 0/30 * * * *")
    @Transactional(readOnly = true)
    public void fillProblemUpdateQueue() {
        Semester semester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
        List<Member> approvedMembers = semesterMemberRepository.findAllMemberBySemesterOrderById(
                semester, ApplicationStatus.APPROVED, List.of(MemberRole.REGULAR, MemberRole.ADMIN));
        int totalCount = approvedMembers.size();
        int addedCount = 0;
        for (Member member : approvedMembers) {
            if (queue.offerToProblemQueue(member.getLinearSolveHandle())) addedCount++;
            else log.error("문제 수 업데이트 큐 포화 상태. {}번 멤버 추가 실패.", member.getId());
        }
        log.info(
                "총 {} 멤버 중, {}명 멤버를 큐에 추가 완료. 현재 문제 수 업데이트 큐 사이즈: {}",
                totalCount,
                addedCount,
                queue.sizeOfProblemQueue());
    }

    @Scheduled(cron = "0 0/30 * * * *")
    @Transactional(readOnly = true)
    public void fillTierUpdateQueue() {
        Semester semester = semesterQueryService
                .getCurrentSemester()
                .orElseThrow(() -> new GeneralException(ErrorStatus.SEMESTER_NOT_FOUND));
        List<Member> approvedMembers = semesterMemberRepository.findAllMemberBySemesterOrderById(
                semester, ApplicationStatus.APPROVED, List.of(MemberRole.REGULAR, MemberRole.ADMIN));
        int totalCount = approvedMembers.size();
        int addedCount = 0;
        for (Member member : approvedMembers) {
            if (queue.offerToTierQueue(member.getLinearSolveHandle())) addedCount++;
            else log.error("티어 업데이트 큐 포화 상태. {}번 멤버 추가 실패.", member.getId());
        }
        log.info("총 {} 멤버 중, {}명 멤버를 큐에 추가 완료. 현재 티어 업데이트 큐 사이즈: {}", totalCount, addedCount, queue.sizeOfTierQueue());
    }

    @Scheduled(fixedRate = 5000)
    public void processProblemUpdateQueue() {
        String bojHandle = queue.pollFromProblemQueue();
        if (bojHandle == null) return;
        SolvedProblemDto solvedProblemDto = solvedAcService.fetchProblemStats(bojHandle);
        ratingScoreService.updateRatingStats(bojHandle, solvedProblemDto);
    }

    @Scheduled(fixedRate = 5000)
    public void processTierUpdateQueue() {
        String bojHandle = queue.pollFromTierQueue();
        if (bojHandle == null) return;
        Tier tier = Tier.getTier(solvedAcService.fetchTier(bojHandle).tier());
        ratingScoreService.updateRatingTier(bojHandle, tier);
    }

    @Scheduled(cron = "0 0 6 * * *")
    @Transactional
    public void resetDailyStatus() {
        // JPA에서 업데이트 하는 것은 엔티티 하나하나 접근하기에 비효율
        // -> JPQL 쿼리를 통해 벌크 연산
        ratingRepository.resetAllDailyScoreAndStreak(Rating.currentServiceDate());
    }
}
