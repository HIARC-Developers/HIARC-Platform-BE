package com.hiarc.hiarc.domain.member.domain.service;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.global.common.annotation.DomainService;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * solved.ac 로그인 한 번을 회원 한 명으로 정하는 규칙.
 *
 * <ol>
 *   <li>같은 solved.ac 계정 번호의 회원이 있으면 그 회원이다. 핸들은 solved.ac 가 지금 알려 준 값으로 맞춘다.
 *   <li>그 핸들을 다른 계정의 회원이 들고 있으면 그 회원이 핸들을 바꿨고 다른 사람이 옛 핸들을 가져간 경우다. 들고 있던 회원의 핸들을 비우고 그 시각을
 *       남긴다. 1번 규칙으로 찾은 회원이 핸들을 바꾼 경우에도 똑같이 본다.
 *   <li>계정 번호로 찾은 회원이 없으면 게스트로 새로 만든다.
 *   <li>구 {@code member} 로 이어 붙이지 않는다. 지난 기록은 표시에만 쓴다.
 * </ol>
 *
 * <p>핸들 유니크 인덱스({@code lower(handle)})는 문장마다 검사되므로, 핸들을 비우는 UPDATE 가 핸들을 차지하는 쓰기보다 먼저 DB 에 닿아야 한다.
 * 그래서 규칙을 두 단계로 나눴다. 애플리케이션 서비스는 {@link #releaseHandleHeldByOthers} 결과가 있으면 flush 한 뒤 {@link #claim} 을
 * 부른다.
 *
 * <p>조회와 저장은 하지 않는다. 필요한 회원은 애플리케이션 서비스가 찾아서 넘긴다.
 */
@DomainService
public class SolvedAcIdentityResolver {

    /**
     * 로그인한 계정이 쓸 핸들을 다른 계정의 회원이 들고 있으면 놓게 한다.
     *
     * @param handleHolder 로그인한 핸들(대소문자 무시)을 지금 들고 있는 회원
     * @return 핸들을 놓은 회원. 놓을 회원이 없으면 빈 값
     */
    public Optional<MemberV3> releaseHandleHeldByOthers(
            SolvedAcMemberInfo info, Optional<MemberV3> handleHolder, OffsetDateTime now) {
        return handleHolder.filter(holder -> !holder.isSameAccount(info)).map(holder -> {
            holder.releaseHandle(now);
            return holder;
        });
    }

    /**
     * 로그인한 계정의 회원을 정한다. 있으면 핸들을 맞추고, 없으면 게스트를 만든다.
     *
     * @param accountOwner 같은 solved.ac 계정 번호의 회원
     * @return 로그인한 회원. 새로 만든 회원은 아직 저장되지 않았다
     */
    public MemberV3 claim(SolvedAcMemberInfo info, Optional<MemberV3> accountOwner) {
        return accountOwner
                .map(member -> {
                    member.syncHandle(info.handle());
                    return member;
                })
                .orElseGet(() -> MemberV3.createGuestOf(info));
    }
}
