package com.hiarc.hiarc.global.linearsolve.api;

import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamRequest;
import com.hiarc.hiarc.global.linearsolve.dto.JoinTeamResponse;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.PostExchange;

/**
 * LinearSolve 파트너 API — 팀 멤버 관리. 명세서 §3.6. 스코프 {@code partner.members.write}.
 *
 * <p>팀은 <b>파트너 토큰 바인딩이 결정</b>하므로 {@code team_id} 를 보내지 않는다.
 *
 * <p>가입은 <b>항상 일반 멤버</b>로 이뤄지고, 운영진 권한은 LinearSolve 에서 직접 부여한다.
 *
 * <p>탈퇴·제명용 {@code DELETE /team/members/?sub=} 는 이번 범위 밖이라 두지 않았다.
 */
public interface LinearSolveTeamApi {

    /**
     * 사용자를 팀에 가입시킨다. 명세서 §3.6.
     *
     * <p><b>재동기화해도 안전하다</b> — 이미 팀원이면 역할·권한을 일절 건드리지 않고 {@code 200 {created:false}} 로 무변경 성공을 준다. 덕분에
     * 이벤트가 몇 번 재제출돼도 결과가 같다.
     *
     * <p>실패는 {@code 409}({@code already_in_another_team} · {@code ambiguous_handle} · {@code
     * seat_limit_exceeded}) · {@code 404}({@code not_found}) · {@code 422}({@code invalid_request}) 로 오고, 전부
     * {@code LinearSolveErrorHandler} 가 재시도 불가 예외로 옮긴다.
     */
    @PostExchange("/team/members/")
    JoinTeamResponse joinTeam(@RequestBody JoinTeamRequest request);
}
