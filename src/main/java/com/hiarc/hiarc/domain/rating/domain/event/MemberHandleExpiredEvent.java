package com.hiarc.hiarc.domain.rating.domain.event;

/**
 * solved.ac 가 핸들에 {@code 404} 로 응답한 사실(핸들 변경으로 추정). 회원 상태 변경은 받는 쪽(member 모듈) 담당.
 * 그사이 다시 로그인해 핸들이 바뀐 회원을 받는 쪽이 걸러내도록 조회에 쓴 핸들을 포함
 */
public record MemberHandleExpiredEvent(Long memberV3Id, String handle) {}
