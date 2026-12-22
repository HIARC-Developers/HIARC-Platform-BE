package com.hiarc.hiarc.domain.rating.application.handler;

import com.hiarc.hiarc.domain.common.status.ActiveStatus;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.application.refresh.RatingRefreshQueue;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberV3Repository;
import com.hiarc.hiarc.domain.semester.dao.SemesterRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMemberV3;
import com.hiarc.hiarc.domain.semester.domain.event.SemesterMemberApprovedEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * 다음 적재 주기를 기다리지 않도록 승인된 학회원을 갱신 큐 맨 앞에 추가(중복 대기가 없어 재시도에도 멱등).
 * {@link SemesterMemberApprovedEvent} 는 현재 학기 가드 없이 발행되므로 진행 중인 학기의 승인 상태인지 재확인
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SemesterMemberApprovedEventHandler {

    private final SemesterMemberV3Repository semesterMemberV3Repository;
    private final SemesterRepository semesterRepository;
    private final RatingRefreshQueue ratingRefreshQueue;

    @ApplicationModuleListener
    public void handleSemesterMemberApproved(SemesterMemberApprovedEvent event) {
        SemesterMemberV3 semesterMember =
                semesterMemberV3Repository.findById(event.semesterMemberV3Id()).orElse(null);
        if (semesterMember == null) {
            log.warn(
                    "[SemesterMemberApprovedEventHandler] SemesterMemberV3 {}를 찾을 수 없어 우선 갱신을 건너뜁니다.",
                    event.semesterMemberV3Id());
            return;
        }
        if (semesterMember.getApplicationStatus() != ApplicationStatus.APPROVED) {
            return;
        }
        Semester current = semesterRepository
                .findBySemesterStatus(ActiveStatus.IN_PROGRESS)
                .orElse(null);
        if (current == null
                || !current.getId().equals(semesterMember.getSemester().getId())) {
            return;
        }
        Long memberV3Id = semesterMember.getMember().getId();
        ratingRefreshQueue.enqueueFirst(memberV3Id);
        log.info("[SemesterMemberApprovedEventHandler] 회원 {}를 레이팅 갱신 큐 맨 앞에 넣었습니다.", memberV3Id);
    }
}
