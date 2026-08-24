package com.hiarc.hiarc.global.linearsolve.api;

import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeRequest;
import com.hiarc.hiarc.global.linearsolve.dto.UpsertNoticeResponse;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.service.annotation.DeleteExchange;
import org.springframework.web.service.annotation.PutExchange;

/**
 * LinearSolve 파트너 API — 스터디 공지 동기화. 명세서 §4.5. 스코프 {@code partner.studies.write}.
 *
 * <p>공지 <b>원본은 하이아크</b>가 갖고 LinearSolve 에는 읽기 전용으로 밀어넣는다. 그래서 <b>목록·단건 조회 API 가 없다</b> — 동기화 상태를 검증하려면
 * LinearSolve 에 추가 요청이 필요하다(명세서 §9.2).
 *
 * <p>운영 전제: LinearSolve 팀 설정에서 <b>"스터디 공지 외부 관리" 토글을 켜 두어야</b> 한다. 켜지 않으면 작성자가 LinearSolve 화면에서 공지를 고칠 수
 * 있고, 그 변경은 하이아크로 돌아오지 않아 양쪽 내용이 갈라진다.
 */
public interface LinearSolveNoticeApi {

    /**
     * 공지 생성·갱신. 명세서 §4.5.
     *
     * @param externalId 하이아크 측 공지 ID이자 멱등 키. 같은 값으로 다시 호출하면 갱신된다.
     */
    @PutExchange("/studies/{studyId}/notices/{externalId}/")
    UpsertNoticeResponse upsertNotice(
            @PathVariable String studyId, @PathVariable String externalId, @RequestBody UpsertNoticeRequest request);

    /** 공지 삭제. 명세서 §4.5 — upsert 와 같은 경로. */
    @DeleteExchange("/studies/{studyId}/notices/{externalId}/")
    void deleteNotice(@PathVariable String studyId, @PathVariable String externalId);
}
