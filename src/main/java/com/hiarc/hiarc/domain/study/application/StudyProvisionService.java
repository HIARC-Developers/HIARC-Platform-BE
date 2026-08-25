package com.hiarc.hiarc.domain.study.application;

import com.hiarc.hiarc.domain.announcement.dao.AnnouncementRepository;
import com.hiarc.hiarc.domain.announcement.domain.event.AnnouncementSyncRequestedEvent;
import com.hiarc.hiarc.domain.study.application.support.StudyRosterAssembler;
import com.hiarc.hiarc.domain.study.dao.StudentRepository;
import com.hiarc.hiarc.domain.study.dao.StudyGroupRepository;
import com.hiarc.hiarc.domain.study.dao.StudyRepository;
import com.hiarc.hiarc.domain.study.domain.Study;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyRequest;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyResponse;
import com.hiarc.hiarc.global.linearsolve.dto.StudyGroupPayload;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersResponse;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveRetryPolicy;
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 스터디·조·스터디원을 LinearSolve 에 프로비저닝한다.
 *
 * <p><b>멱등하다.</b> {@code POST /studies} 는 {@code external_id} 기준 멱등이고 {@code PUT .../members} 는 full-sync 라,
 * 몇 번을 다시 돌려도 결과가 같다. 재시도가 안전하다는 뜻이며 이벤트 리스너가 그 성질에 기댄다.
 *
 * <p><b>재시도 판정은 리스너가 아니라 여기서 한다.</b> {@code @Transactional} 인 이 메서드가 예외를 던지면 참여 중인
 * 트랜잭션이 rollback-only 로 표시돼, 리스너가 잡아 삼켜도 커밋 시점에 {@code UnexpectedRollbackException} 이 터진다.
 *
 * <p><b>부분 실패를 전체 실패로 만들지 않는다.</b> 타 팀 소속 계정은 {@code unknown_handles}/{@code conflict_handles} 로
 * 돌아올 뿐 호출 자체는 성공한다(한 사용자 = 팀 1개라는 LinearSolve 제약). 명세가 그렇게 설계된 이상 여기서 예외로 승격하면
 * 계정 하나 때문에 스터디 전체가 동기화되지 않는다 — 건수만 남기고 성공으로 친다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StudyProvisionService {

    private final StudyRepository studyRepository;
    private final StudentRepository studentRepository;
    private final StudyGroupRepository studyGroupRepository;
    private final LinearSolvePartnerService linearSolvePartnerService;

    /**
     * 크로스 모듈 <b>읽기</b> 의존 — study 가 announcement 를 읽는 것은 허용된 방향이다({@code CommonStudyService} 선례).
     * 최초 프로비저닝 직후 밀린 공지를 찾아내는 용도로만 쓴다. 공지를 쓰지는 않는다 — 동기화는 이벤트로 위임한다.
     */
    private final AnnouncementRepository announcementRepository;

    private final ApplicationEventPublisher eventPublisher;

    /**
     * 스터디 1건을 프로비저닝한다. 최초면 생성, 이후면 명단 full-sync.
     *
     * <p><b>트랜잭션 경계에 관해.</b> 계획은 "외부 호출은 트랜잭션 밖" 이었으나 그대로 두지 않았다. 이 메서드의 유일한 호출자인
     * {@code @ApplicationModuleListener} 가 {@code @Transactional(REQUIRES_NEW)} 를 이미 열고 들어오기 때문에, 여기서
     * 경계를 쪼개도 커넥션은 어차피 잡혀 있다 — 쪼갠 만큼 코드만 복잡해지고 얻는 것이 없다. 대신 커넥션 점유 시간은
     * HTTP 타임아웃(connect 3s / read 15s, {@code application-linearsolve.yml})이 상한을 정한다.
     */
    @Transactional
    public void provision(Long studyId) {
        Study study = studyRepository.findById(studyId).orElse(null);
        if (study == null) {
            log.warn("[StudyProvision] 스터디 {}를 찾을 수 없어 프로비저닝을 건너뜁니다.", studyId);
            return;
        }

        // 비공개 스터디는 LinearSolve 로 보내지 않는다 (부록 A D28).
        if (!study.isPublicStudy()) {
            log.debug("[StudyProvision] 비공개 스터디라 프로비저닝을 건너뜁니다. studyId={}", studyId);
            return;
        }

        List<StudyGroupPayload> groups = StudyRosterAssembler.assemble(
                study,
                studentRepository.findAllByStudy(study),
                studyGroupRepository.findAllByStudyIdOrderById(studyId));

        try {
            if (study.isProvisionedToLinearSolve()) {
                syncMembers(study, groups);
            } else {
                createStudy(study, groups);
                // 최초 프로비저닝 직후에만 한다. 그전에 쓰인 공지들은 동기화 대상 조건 ④(스터디가 프로비저닝돼 있을 것)를
                // 넘지 못해 한 번도 올라간 적이 없고, 공지 쪽에는 다시 시도할 계기가 없다 — 여기서 깨워 주지 않으면 영영 밀린다.
                backfillAnnouncements(study.getId());
            }
        } catch (RuntimeException e) {
            // 재시도해도 결과가 같은 오류까지 던지면 EventRetryManager 가 5초마다 영원히 같은 실패를 반복한다.
            // Study 에는 공지처럼 실패를 적어 둘 자리가 없으므로 error 로그가 유일한 흔적이다.
            if (LinearSolveRetryPolicy.isRetryable(e)) {
                throw e;
            }
            log.error("[StudyProvision] 재시도해도 해소되지 않는 오류라 재시도 대상에서 제외합니다. studyId={}", studyId, e);
            return;
        }
        study.markMembersSynced(OffsetDateTime.now());
    }

    /**
     * 이 스터디의 공개 스터디 공지를 전부 다시 동기화시킨다.
     *
     * <p>직접 밀어넣지 않고 공지 도메인 이벤트를 발행한다 — 대상 판정·페이로드 구성·실패 기록은 전부
     * {@code AnnouncementSyncService} 의 몫이고, 여기서 그 로직을 흉내 내면 두 벌이 된다.
     */
    private void backfillAnnouncements(Long studyId) {
        List<Long> announcementIds = announcementRepository.findPublicStudyAnnouncementIds(studyId);
        if (announcementIds.isEmpty()) {
            return;
        }
        announcementIds.forEach(id -> eventPublisher.publishEvent(new AnnouncementSyncRequestedEvent(id)));
        log.info("[StudyProvision] 프로비저닝 직후 밀린 공지 {}건의 동기화를 요청했습니다. studyId={}", announcementIds.size(), studyId);
    }

    private void createStudy(Study study, List<StudyGroupPayload> groups) {
        CreateStudyResponse response = linearSolvePartnerService.createStudy(new CreateStudyRequest(
                String.valueOf(study.getId()), study.getName(), study.getIntroduction(), groups));

        study.markProvisioned(response.studyId());
        log.info(
                "[StudyProvision] 스터디를 LinearSolve 에 생성했습니다. studyId={} linearSolveStudyId={} created={} 조={}",
                study.getId(),
                response.studyId(),
                response.created(),
                groups.size());
        warnSkippedHandles(study.getId(), response.unknownHandles(), null);
    }

    private void syncMembers(Study study, List<StudyGroupPayload> groups) {
        SyncStudyMembersResponse response = linearSolvePartnerService.syncStudyMembers(
                study.getLinearSolveStudyId(), new SyncStudyMembersRequest(groups));

        log.info(
                "[StudyProvision] 스터디 명단을 동기화했습니다. studyId={} linearSolveStudyId={} 조={} 인원={}",
                study.getId(),
                study.getLinearSolveStudyId(),
                groups.size(),
                countMembers(groups));
        warnSkippedHandles(study.getId(), response.unknownHandles(), response.ambiguousHandles());
    }

    /**
     * 파사드가 이미 핸들 목록을 경고 로그로 남긴다. 여기서는 <b>건수</b>를 스터디 단위로 한 번 더 남긴다 — 운영자가 보는 것은
     * "이 스터디에서 몇 명이 빠졌나" 이고, 그 숫자가 0 이 아니면 사전 확인(OPERATIONS.md)이 덜 된 것이다.
     */
    private void warnSkippedHandles(Long studyId, List<String> unknownHandles, List<String> ambiguousHandles) {
        int unknown = unknownHandles == null ? 0 : unknownHandles.size();
        int ambiguous = ambiguousHandles == null ? 0 : ambiguousHandles.size();
        if (unknown + ambiguous > 0) {
            log.warn(
                    "[StudyProvision] LinearSolve 가 받아들이지 않은 계정이 있습니다. studyId={} unknown={} ambiguous={}"
                            + " — 팀에 없거나 존재하지 않는 핸들, 또는 대소문자 변형 계정이 여럿이라 특정할 수 없는 핸들입니다."
                            + " 동기화는 성공으로 처리합니다.",
                    studyId,
                    unknown,
                    ambiguous);
        }
    }

    private static int countMembers(List<StudyGroupPayload> groups) {
        return groups.stream().mapToInt(group -> group.members().size()).sum();
    }
}
