package com.hiarc.hiarc.domain.member.domain.service;

import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.global.common.annotation.DomainService;
import java.time.OffsetDateTime;
import java.util.Optional;

/**
 * {@link #releaseHandleHeldByOthers} 결과가 있으면 반드시 flush 한 뒤 {@link #claim} 호출. 핸들 유니크 인덱스가 문장마다
 * 검사되므로 핸들을 비우는 UPDATE 가 먼저 DB 에 닿아야 함. 구 {@code member} 와는 연결하지 않음
 */
@DomainService
public class SolvedAcIdentityResolver {

    /**
     * 다른 계정의 회원이 같은 핸들을 들고 있으면, 그 회원이 핸들을 바꾸고 옛 핸들을 넘긴 것으로 보고 비움
     *
     * @param handleHolder 로그인한 핸들(대소문자 무시)을 지금 들고 있는 회원
     * @return 핸들을 비운 회원. 비울 회원이 없으면 빈 값
     */
    public Optional<MemberV3> releaseHandleHeldByOthers(
            SolvedAcMemberInfo info, Optional<MemberV3> handleHolder, OffsetDateTime now) {
        return handleHolder.filter(holder -> !holder.isSameAccount(info)).map(holder -> {
            holder.releaseHandle(now);
            return holder;
        });
    }

    /**
     * @param accountOwner 같은 solved.ac 계정 번호의 회원
     * @return 로그인한 회원. 새로 만든 회원은 아직 저장되지 않은 상태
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
