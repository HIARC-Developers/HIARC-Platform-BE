package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.common.status.ApplicationStatus;
import com.hiarc.hiarc.domain.rating.domain.Tier;
import com.hiarc.hiarc.domain.semester.application.SemesterQueryService;
import com.hiarc.hiarc.domain.semester.dao.SemesterMemberRepository;
import com.hiarc.hiarc.domain.semester.domain.Semester;
import com.hiarc.hiarc.domain.semester.domain.SemesterMember;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.properties.LinearSolvePartnerProperties;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 레이팅 15분 배치.
 *
 * <p>구조는 구 {@code RatingSchedulerService} 의 <b>인메모리 큐 + 5초 폴링</b>을 대체한다. 구 방식은 30분마다 전원을 큐 2개에 다시
 * 적재하고 5초에 1건씩 소비했다 — 30분당 약 360건이라 <b>승인 회원이 360명을 넘으면 큐가 단조 증가하다 1200 캡에서 조용히 누락</b>됐다. 배치 API 는
 * 한 번에 200명을 처리하므로 큐 자체가 필요 없다.
 *
 * <p><b>트랜잭션 경계.</b> 이 클래스의 스케줄 메서드는 {@code @Transactional} 이 아니다. 외부 호출이 트랜잭션 안에 있으면 네트워크 지연만큼 DB
 * 커넥션을 붙잡는다. 반영은 {@link RatingV2ScoreService} 의 메서드 단위 트랜잭션에서 일어나고, 그 덕에 <b>한 회원의 실패가 나머지를 말아먹지
 * 않는다</b>.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingBatchScheduler {

    private static final List<MemberRole> TARGET_ROLES = List.of(MemberRole.REGULAR, MemberRole.ADMIN);

    private final SemesterQueryService semesterQueryService;
    private final SemesterMemberRepository semesterMemberRepository;
    private final LinearSolvePartnerService partnerService;
    private final RatingV2ScoreService ratingV2ScoreService;
    private final LinearSolvePartnerProperties partnerProperties;

    /**
     * 현재 학기 학회원의 티어를 갱신한다.
     *
     * <p><b>왜 도메인이 직접 자르는가.</b> 파사드의 {@code fetchTiers} 는 {@code solved-stats} 와 달리 <b>분할 병합을 하지
     * 않는다</b> — 200명을 넘기면 {@code LINEARSOLVE_TOO_MANY_HANDLES} 를 던진다. 명단이 너무 크다는 사실을 조용한 다중 호출로 감추지
     * 않겠다는 의도된 설계라 파사드를 고치지 않고, 학회 규모가 200명을 넘을 때를 대비해 여기서 자른다.
     */
    @Scheduled(cron = "0 0/15 * * * *")
    public void refreshTiers() {
        Semester semester = semesterQueryService.getCurrentSemester().orElse(null);
        if (semester == null) {
            // 학기 전환 중에는 정상적으로 발생한다. 예외로 만들면 15분마다 스택트레이스만 쌓인다.
            log.info("레이팅 티어 배치: 진행 중인 학기가 없어 건너뛴다.");
            return;
        }

        Map<String, SemesterMember> byHandle = targetMembersByNormalizedHandle(semester);
        if (byHandle.isEmpty()) {
            log.info("레이팅 티어 배치: 대상 학회원이 없어 건너뛴다.");
            return;
        }

        List<String> handles = List.copyOf(byHandle.keySet());
        int updated = 0;
        for (List<String> chunk : chunk(handles)) {
            updated += refreshTierChunk(chunk, byHandle);
        }
        log.info("레이팅 티어 배치 완료: 대상 {}명 중 {}명 갱신.", handles.size(), updated);
    }

    /** @return 이 청크에서 실제로 갱신한 인원 수 */
    private int refreshTierChunk(List<String> chunk, Map<String, SemesterMember> byHandle) {
        List<PartnerUserResponse> responses;
        try {
            responses = partnerService.fetchTiers(chunk);
        } catch (RuntimeException e) {
            // 청크 단위로 격리한다. 레이트 리밋이든 스키마 불일치든 다음 틱에 다시 시도된다.
            log.error("레이팅 티어 배치: {}건 청크 조회 실패. 다음 틱에 재시도한다.", chunk.size(), e);
            return 0;
        }

        int updated = 0;
        for (PartnerUserResponse response : responses) {
            if (updateOne(response, byHandle)) {
                updated++;
            }
        }
        logMissing(chunk, responses);
        return updated;
    }

    private boolean updateOne(PartnerUserResponse response, Map<String, SemesterMember> byHandle) {
        if (response == null || !StringUtils.hasText(response.handle())) {
            log.warn("레이팅 티어 배치: 핸들 없는 응답을 건너뛴다.");
            return false;
        }

        SemesterMember semesterMember = byHandle.get(normalize(response.handle()));
        if (semesterMember == null) {
            // 응답 핸들이 우리 명단에 없다 — 파트너 쪽 팀 구성이 어긋났다는 신호다.
            log.warn("레이팅 티어 배치: 명단에 없는 핸들 응답 handle={}", response.handle());
            return false;
        }
        if (response.tier() == null || response.tier().level() == null) {
            log.warn("레이팅 티어 배치: 티어가 비어 있는 응답 handle={}", response.handle());
            return false;
        }

        try {
            ratingV2ScoreService.updateTier(
                    semesterMember, Tier.getTier(response.tier().level()));
            return true;
        } catch (RuntimeException e) {
            // 회원 단위로 격리한다 — 한 명의 실패가 나머지 199명을 막지 않는다.
            log.warn("레이팅 티어 배치: 갱신 실패 handle={}", response.handle(), e);
            return false;
        }
    }

    private void logMissing(List<String> requested, List<PartnerUserResponse> responses) {
        List<String> answered = responses.stream()
                .filter(response -> response != null && StringUtils.hasText(response.handle()))
                .map(response -> normalize(response.handle()))
                .toList();
        List<String> missing =
                requested.stream().filter(handle -> !answered.contains(handle)).toList();
        if (!missing.isEmpty()) {
            log.warn("레이팅 티어 배치: 응답에 없는 핸들 {}건: {}", missing.size(), missing);
        }
    }

    /**
     * 갱신 대상을 <b>정규화 핸들</b>로 색인한다.
     *
     * <p>대소문자를 낮춰 담는 이유: LinearSolve 는 조회를 대소문자 무관으로 받고 응답에는 <b>정규화된 핸들</b>을 준다. 요청에 보낸 문자열과 응답의
     * 문자열이 다를 수 있어, 그대로 비교하면 되매기기에 실패한다. 이슈 1 이 애플리케이션을 {@code IgnoreCase} 로 일원화했고 V7 이
     * {@code lower(linear_solve_handle)} 유니크 인덱스로 DB 축까지 맞춰 뒀으므로 소문자 키는 회원과 1:1 이다.
     *
     * <p>핸들이 없는 회원(OIDC 이전 계정 등)은 조회할 방법이 없어 제외한다.
     */
    private Map<String, SemesterMember> targetMembersByNormalizedHandle(Semester semester) {
        List<SemesterMember> members = semesterMemberRepository.findAllWithMemberBySemesterAndRoles(
                semester, ApplicationStatus.APPROVED, TARGET_ROLES);

        Map<String, SemesterMember> byHandle = new LinkedHashMap<>();
        int withoutHandle = 0;
        for (SemesterMember semesterMember : members) {
            String handle = semesterMember.getMember().getLinearSolveHandle();
            if (!StringUtils.hasText(handle)) {
                withoutHandle++;
                continue;
            }
            byHandle.putIfAbsent(normalize(handle), semesterMember);
        }
        if (withoutHandle > 0) {
            log.info("레이팅 배치: 핸들이 없어 제외한 학회원 {}명.", withoutHandle);
        }
        return byHandle;
    }

    private List<List<String>> chunk(List<String> handles) {
        int size = partnerProperties.maxHandlesPerRequest();
        List<List<String>> chunks = new ArrayList<>();
        for (int start = 0; start < handles.size(); start += size) {
            chunks.add(handles.subList(start, Math.min(start + size, handles.size())));
        }
        return chunks;
    }

    private static String normalize(String handle) {
        return handle.toLowerCase(Locale.ROOT);
    }
}
