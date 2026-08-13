package com.hiarc.hiarc.domain.study.domain.event;

/**
 * 스터디 구성(스터디 자체·조 편성·스터디원 명단·공개 여부)이 바뀌어 LinearSolve 프로비저닝이 필요함을 알린다 — 페이로드는 ID만.
 *
 * <p><b>무엇이 바뀌었는지 담지 않는다.</b> 리스너가 하는 일은 어차피 현재 DB 상태로 전체 명단을 다시 만들어 full-sync 하는 것이라,
 * 변경 내역을 실어 보내도 쓰이지 않는다. 덕분에 이 이벤트는 몇 번 중복 처리돼도 결과가 같다.
 */
public record StudyProvisionRequestedEvent(Long studyId) {}
