package com.hiarc.hiarc.domain.study.application;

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
import java.time.OffsetDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 스터디·조·스터디원을 LinearSolve 에 프로비저닝한다.
 *
 * <p><b>멱등하다.</b> {@code POST /studies} 는 {@code external_id} 기준 멱등이고 {@code PUT .../members} 는 full-sync 라,
 * 몇 번을 다시 돌려도 결과가 같다. 재시도가 안전하다는 뜻이며 이벤트 리스너가 그 성질에 기댄다.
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

        if (study.isProvisionedToLinearSolve()) {
            syncMembers(study, groups);
        } else {
            createStudy(study, groups);
        }
        study.markMembersSynced(OffsetDateTime.now());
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
        warnSkippedHandles(study.getId(), response.unknownHandles(), response.conflictHandles());
    }

    /**
     * 파사드가 이미 핸들 목록을 경고 로그로 남긴다. 여기서는 <b>건수</b>를 스터디 단위로 한 번 더 남긴다 — 운영자가 보는 것은
     * "이 스터디에서 몇 명이 빠졌나" 이고, 그 숫자가 0 이 아니면 사전 확인(OPERATIONS.md)이 덜 된 것이다.
     */
    private void warnSkippedHandles(Long studyId, List<String> unknownHandles, List<String> conflictHandles) {
        int unknown = unknownHandles == null ? 0 : unknownHandles.size();
        int conflict = conflictHandles == null ? 0 : conflictHandles.size();
        if (unknown + conflict > 0) {
            log.warn(
                    "[StudyProvision] LinearSolve 가 받아들이지 않은 계정이 있습니다. studyId={} unknown={} conflict={}"
                            + " — 타 팀 소속이거나 존재하지 않는 핸들입니다. 동기화는 성공으로 처리합니다.",
                    studyId,
                    unknown,
                    conflict);
        }
    }

    private static int countMembers(List<StudyGroupPayload> groups) {
        return groups.stream().mapToInt(group -> group.members().size()).sum();
    }
}
