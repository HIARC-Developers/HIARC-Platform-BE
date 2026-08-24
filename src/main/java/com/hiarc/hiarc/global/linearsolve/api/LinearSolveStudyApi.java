package com.hiarc.hiarc.global.linearsolve.api;

import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyRequest;
import com.hiarc.hiarc.global.linearsolve.dto.CreateStudyResponse;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersRequest;
import com.hiarc.hiarc.global.linearsolve.dto.SyncStudyMembersResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.PostExchange;
import org.springframework.web.service.annotation.PutExchange;

/**
 * LinearSolve 파트너 API — 스터디 프로비저닝. 명세서 §4.4. 스코프 {@code partner.studies.write}.
 *
 * <p>{@code external_id} 기반 멱등이라 재시도해도 중복 생성되지 않는다.
 */
public interface LinearSolveStudyApi {

    /** 스터디 생성·갱신. 명세서 §4.4 — 요청의 {@code external_id} 가 멱등 키다. */
    @PostExchange("/studies/")
    CreateStudyResponse createStudy(@RequestBody CreateStudyRequest request);

    /**
     * 스터디원·조 편성 동기화. 명세서 §4.4.
     *
     * <p><b>전체 동기화</b>다 — 보낸 명단이 최종 상태가 되고 빠진 사람은 제외된다. 부분 전송 금지.
     *
     * @param studyId LinearSolve 가 부여한 스터디 ID({@link CreateStudyResponse#studyId()}). 하이아크의
     *     {@code external_id} 가 아니다.
     */
    @PutExchange("/studies/{studyId}/members/")
    SyncStudyMembersResponse syncMembers(@PathVariable String studyId, @RequestBody SyncStudyMembersRequest request);
}
