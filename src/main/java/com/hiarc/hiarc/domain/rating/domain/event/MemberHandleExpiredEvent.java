package com.hiarc.hiarc.domain.rating.domain.event;

/**
 * solved.ac 가 회원의 핸들을 모른다고 답했다({@code 404}). 회원이 solved.ac 에서 핸들을 바꾼 것으로 보인다.
 *
 * <p>핸들을 어떻게 다룰지는 받는 쪽(member 모듈)이 정한다. 레이팅은 회원 상태를 직접 바꾸지 않는다.
 *
 * <p>페이로드에 번호와 함께 조회에 쓴 핸들을 싣는다. 그사이 회원이 다시 로그인해 새 핸들을 받았다면 받는 쪽이 지금 핸들과 비교해 아무것도 하지 않는다.
 * 핸들은 공개 식별자라 레지스트리({@code event_publication})에 남아도 된다.
 *
 * @param memberV3Id 회원 번호({@code member_v3_id})
 * @param handle solved.ac 에 조회한 핸들
 */
public record MemberHandleExpiredEvent(Long memberV3Id, String handle) {}
