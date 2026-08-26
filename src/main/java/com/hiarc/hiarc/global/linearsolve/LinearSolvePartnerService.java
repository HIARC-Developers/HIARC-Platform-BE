package com.hiarc.hiarc.global.linearsolve;

import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveNoticeApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveScoreboardApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveStudyApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveTeamApi;
import com.hiarc.hiarc.global.linearsolve.api.LinearSolveUserApi;
import com.hiarc.hiarc.global.linearsolve.dto.AssignmentListResponse;
import com.hiarc.hiarc.global.linearsolve.dto.AssignmentSummary;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyRequest;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyResponse;
import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamRequest;
import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamResponse;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserListResponse;
import com.hiarc.hiarc.global.linearsolve.dto.PartnerUserResponse;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardProblem;
import com.hiarc.hiarc.global.linearsolve.dto.ScoreboardResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SolvedStatsResult;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersResponse;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeRequest;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeResponse;
import com.hiarc.hiarc.global.linearsolve.dto.UserSolvedStats;
import com.hiarc.hiarc.global.linearsolve.support.LinearSolveRequestGuard;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

/**
 * LinearSolve 파트너 API 의 도메인 진입점. 명세서 §4.
 *
 * <p>도메인 코드는 {@code api/} 의 {@code @HttpExchange} 인터페이스를 직접 주입받지 말고 이 클래스를 쓴다. 명세서 §8 체크리스트 중 <b>클라이언트가
 * 책임지는 항목</b>이 여기 모여 있기 때문이다:
 *
 * <ul>
 *   <li>200명·1일 제약을 호출 <b>전에</b> 검증하고, 초과 명단은 자동으로 나눠 호출한다
 *   <li>{@code missing_handles} · {@code unknown_handles} · {@code author_fallback} 을 삼키지 않고 반환값에 실어
 *       올리면서 동시에 경고 로그를 남긴다
 *   <li>필수 필드가 비면 {@code LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH} 로 즉시 드러낸다 — 명세가 초안(v0.4)이라
 *       필드명·형태가 바뀔 수 있고, 조용히 null 로 흘러 들어가면 집계가 틀어진 뒤에야 발견된다
 * </ul>
 *
 * <p>통합 테스트는 이 클래스를 {@code @MockitoBean} 으로 대체해 실제 호출을 차단한다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LinearSolvePartnerService {

    private final LinearSolveUserApi userApi;
    private final LinearSolveScoreboardApi scoreboardApi;
    private final LinearSolveStudyApi studyApi;
    private final LinearSolveNoticeApi noticeApi;
    private final LinearSolveTeamApi teamApi;
    private final LinearSolveRequestGuard requestGuard;

    // --- 사용자 (§4.1 · §4.2) -------------------------------------------------

    /** 단건 티어 조회. 명세서 §4.1. */
    public PartnerUserResponse fetchTier(String handle) {
        return validateUser(userApi.getUser(handle));
    }

    /**
     * 다건 티어 조회. 명세서 §4.1.
     *
     * <p>분할 병합을 하지 않는다 — 티어는 {@code solved-stats} 와 달리 배치 크기를 넘길 일이 드물고, 조용히 여러 번 호출하는 것보다 명단이 너무 크다는
     * 사실을 드러내는 편이 낫다.
     *
     * <p>응답 봉투는 {@code solved-stats} 와 같다(2026-08-26 실측, 이슈 #189). 미확인 핸들은 요청 실패가 아니라
     * {@code missing_handles} 로 내려오므로 예외로 만들지 않고 경고로 드러낸다 — §3.4 의 스킵 정책과 같은 태도다.
     */
    public List<PartnerUserResponse> fetchTiers(List<String> handles) {
        requestGuard.validateHandleCount(handles);
        PartnerUserListResponse response = userApi.getUsers(String.join(",", handles));
        if (response == null || response.users() == null) {
            throw schemaMismatch("GET /users/ 응답에 users 가 없다");
        }
        if (!CollectionUtils.isEmpty(response.missingHandles())) {
            log.warn(
                    "LinearSolve 티어 조회 미확인 핸들 {}건: {}",
                    response.missingHandles().size(),
                    response.missingHandles());
        }
        return response.users().values().stream().map(this::validateUser).toList();
    }

    /**
     * 기간별 푼 문제 배치 조회. 명세서 §4.2 — 이 클라이언트의 핵심 경로다.
     *
     * <p>{@code [from, to)} 반개구간이며 최대 1일이다. 핸들이 200명을 넘으면 자동으로 나눠 호출하고 결과를 합친다.
     *
     * <p>티어는 풀이 시작 시점 값이 고정되어 있어 같은 구간을 다시 조회해도 값이 같다 — <b>백필이 안전하고 스냅샷을 따로 보관할 필요가 없다.</b>
     */
    public SolvedStatsResult fetchSolvedStats(List<String> handles, OffsetDateTime from, OffsetDateTime to) {
        requestGuard.validateRange(from, to);
        List<List<String>> chunks = requestGuard.chunkHandles(handles);

        Map<String, UserSolvedStats> mergedUsers = new LinkedHashMap<>();
        List<String> mergedMissing = new ArrayList<>();

        for (List<String> chunk : chunks) {
            SolvedStatsResponse response =
                    userApi.getSolvedStats(SolvedStatsRequest.withTierBreakdown(chunk, from, to));
            if (response == null || response.users() == null) {
                throw schemaMismatch("POST /users/solved-stats/ 응답에 users 가 없다");
            }
            mergedUsers.putAll(response.users());
            if (!CollectionUtils.isEmpty(response.missingHandles())) {
                mergedMissing.addAll(response.missingHandles());
            }
        }

        if (!mergedMissing.isEmpty()) {
            // 전체를 실패시키지 않는 것이 명세의 의도지만, 명단이 어긋났다는 신호는 남겨야 한다.
            log.warn("LinearSolve solved-stats 미확인 핸들 {}건: {}", mergedMissing.size(), mergedMissing);
        }
        return new SolvedStatsResult(Map.copyOf(mergedUsers), List.copyOf(mergedMissing));
    }

    // --- 스코어보드 (§4.3) ------------------------------------------------------

    /** 과제·이벤트 목록. 명세서 §4.3 — 과제 ID 하드코딩을 피하기 위한 조회다. */
    public List<AssignmentSummary> fetchAssignments() {
        AssignmentListResponse response = scoreboardApi.getAssignments();
        if (response == null || response.results() == null) {
            throw schemaMismatch("GET /assignments 응답에 results 가 없다");
        }
        return response.results();
    }

    /**
     * 과제 스코어보드. 명세서 §4.3.
     *
     * <p>필수·선택 문제셋은 과제 2건이므로 각각 호출해야 한다.
     */
    public ScoreboardResponse fetchScoreboard(String assignmentId) {
        ScoreboardResponse response = scoreboardApi.getScoreboard(assignmentId);
        if (response == null || response.problems() == null || response.users() == null) {
            throw schemaMismatch("GET /assignments/%s/scoreboard 응답이 비었다".formatted(assignmentId));
        }
        for (ScoreboardProblem problem : response.problems()) {
            // solved_problems 가 이 id 를 키로 쓰므로, 비면 채점 자체가 성립하지 않는다.
            if (problem.id() == null) {
                throw schemaMismatch("스코어보드 문제에 id 가 없다: assignmentId=%s".formatted(assignmentId));
            }
        }
        return response;
    }

    // --- 스터디 (§4.4) ---------------------------------------------------------

    /** 스터디 생성·갱신. 명세서 §4.4 — {@code externalId} 멱등이라 재시도해도 중복 생성되지 않는다. */
    public CreateStudyResponse createStudy(CreateStudyRequest request) {
        CreateStudyResponse response = studyApi.createStudy(request);
        if (response == null || response.studyId() == null) {
            throw schemaMismatch("POST /studies/ 응답에 study_id 가 없다");
        }
        warnUnknownHandles("POST /studies/", response.unknownHandles(), response.ambiguousHandles());
        return response;
    }

    /**
     * 스터디원·조 편성 동기화. 명세서 §4.4.
     *
     * <p><b>전체 동기화다.</b> {@code request} 에 담기지 않은 사람은 스터디에서 제외되므로 호출자는 항상 전체 명단을 넘겨야 한다.
     */
    public SyncStudyMembersResponse syncStudyMembers(String studyId, SyncStudyMembersRequest request) {
        SyncStudyMembersResponse response = studyApi.syncMembers(studyId, request);
        if (response == null) {
            throw schemaMismatch("PUT /studies/%s/members/ 응답이 비었다".formatted(studyId));
        }
        warnUnknownHandles(
                "PUT /studies/%s/members/".formatted(studyId), response.unknownHandles(), response.ambiguousHandles());
        return response;
    }

    // --- 공지 (§4.5) -----------------------------------------------------------

    /**
     * 스터디 공지 생성·갱신. 명세서 §4.5 — {@code externalId} 는 하이아크 측 공지 ID이자 멱등 키다.
     *
     * <p>작성자로 지정한 핸들이 팀 밖이면 공지가 거부되는 대신 팀 주인으로 대체되고 그 사유가 {@code author_fallback} 으로 돌아온다. 조용히 넘어가면
     * 공지 작성자가 엉뚱한 계정으로 남으므로 경고를 남긴다.
     */
    public UpsertNoticeResponse upsertNotice(String studyId, String externalId, UpsertNoticeRequest request) {
        UpsertNoticeResponse response = noticeApi.upsertNotice(studyId, externalId, request);
        if (response == null || response.noticeId() == null) {
            throw schemaMismatch("PUT /studies/%s/notices/%s 응답에 notice_id 가 없다".formatted(studyId, externalId));
        }
        if (response.authorFallback() != null) {
            log.warn(
                    "LinearSolve 공지 작성자가 팀 주인으로 대체됐다: studyId={} externalId={} requested={} reason={}",
                    studyId,
                    externalId,
                    request.authorHandle(),
                    response.authorFallback());
        }
        return response;
    }

    /** 스터디 공지 삭제. 명세서 §4.5. */
    public void deleteNotice(String studyId, String externalId) {
        noticeApi.deleteNotice(studyId, externalId);
    }

    // --- 팀 (§3.6) -------------------------------------------------------------

    /**
     * 학회원을 HI-ARC 팀에 가입시킨다. 명세서 §3.6.
     *
     * <p><b>재동기화해도 안전하다</b> — 이미 팀원이면 역할·권한을 건드리지 않고 {@code created=false} 로 무변경 성공을 준다. 호출부는 성공/실패만
     * 보면 되고 중복 호출을 걱정하지 않아도 된다.
     *
     * <p>팀은 파트너 토큰 바인딩이 정하므로 팀 식별자를 넘기지 않는다. 가입은 항상 일반 멤버로 이뤄진다.
     *
     * @param sub OIDC 로그인 세션에서 얻은 값이어야 한다. 사용자가 입력한 값을 그대로 넘기면 엉뚱한 사람이 팀에 편입되고, LinearSolve 는 한 사람이
     *     팀 하나에만 속할 수 있어 그 사람이 자기 팀 활동을 못 하게 된다(명세서 §3.6 경고).
     * @throws GeneralException {@code sub} 가 비었을 때({@code LINEARSOLVE_INVALID_REQUEST}) — 어차피 {@code 422} 라
     *     왕복이 레이트 리밋만 태운다. {@link LinearSolveRequestGuard} 와 같은 철학이다.
     */
    public JoinTeamResponse joinTeam(String sub) {
        if (!StringUtils.hasText(sub)) {
            throw new GeneralException(ErrorStatus.LINEARSOLVE_INVALID_REQUEST);
        }
        JoinTeamResponse response = teamApi.joinTeam(new JoinTeamRequest(sub));
        // created 는 신규 가입과 무변경 성공을 가르는 유일한 신호다. team_member_count 는 부가 정보라 검증하지 않는다.
        if (response == null || response.created() == null) {
            throw schemaMismatch("POST /team/members/ 응답에 created 가 없다");
        }
        return response;
    }

    // --- 공통 -----------------------------------------------------------------

    private PartnerUserResponse validateUser(PartnerUserResponse user) {
        // level 은 정렬·비교의 유일한 축이다(label 은 표시용). 비면 레이팅 반영이 불가능하다.
        if (user == null
                || user.handle() == null
                || user.tier() == null
                || user.tier().level() == null) {
            throw schemaMismatch("사용자 응답에 handle 또는 tier.level 이 없다");
        }
        return user;
    }

    /**
     * 스킵된 핸들을 드러낸다. 명세서 v0.5.2 §3.4 는 스킵된 사람 때문에 요청 전체를 실패시키지 않으므로, 로그가 유일한 신호다.
     *
     * <p>두 목록의 의미가 다르다: {@code unknown} 은 가입되지 않았거나 팀 밖인 계정이고, {@code ambiguous} 는 대소문자 변형
     * 계정이 여럿이라 한 사람으로 특정할 수 없는 경우다. 후자는 명단이 아니라 <b>계정 정리</b>가 필요하다.
     */
    private void warnUnknownHandles(String context, List<String> unknown, List<String> ambiguous) {
        if (!CollectionUtils.isEmpty(unknown)) {
            log.warn("LinearSolve {} — 가입되지 않았거나 팀 밖이라 추가되지 않은 핸들 {}건: {}", context, unknown.size(), unknown);
        }
        if (!CollectionUtils.isEmpty(ambiguous)) {
            log.warn("LinearSolve {} — 대소문자 변형 계정이 여럿이라 특정할 수 없는 핸들 {}건: {}", context, ambiguous.size(), ambiguous);
        }
    }

    /** 명세와 어긋난 응답. 즉시 드러내고 LinearSolve 와 협의해야 한다(명세서 §8). */
    private GeneralException schemaMismatch(String detail) {
        log.error("LinearSolve 응답 스키마 불일치: {}", detail);
        return new GeneralException(ErrorStatus.LINEARSOLVE_RESPONSE_SCHEMA_MISMATCH);
    }
}
