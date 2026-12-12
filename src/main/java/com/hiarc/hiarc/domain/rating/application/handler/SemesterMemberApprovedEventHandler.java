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
 * 학회원이 승인되면 그 회원을 레이팅 갱신 큐 맨 앞에 넣는다. 다음 적재 주기를 기다리지 않고 랭킹과 프로필에 레이팅이 보이게 하려는 것이다.
 *
 * <p>{@link SemesterMemberApprovedEvent} 는 현재 학기 가드 없이 발행되므로 지난 학기나 다음 학기 승인도 들어온다. 학회원 기록을 다시 읽어 지금도
 * 승인 상태이고 진행 중인 학기일 때만 넣는다. 그 밖의 판정(회원이 없음, 핸들을 다시 확인해야 함)은 갱신기가 꺼낼 때 다시 본다.
 *
 * <p>멱등성: 큐는 같은 회원을 한 번만 기다리게 하므로 재시도로 여러 번 실행돼도 한 번 넣은 것과 같다.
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
