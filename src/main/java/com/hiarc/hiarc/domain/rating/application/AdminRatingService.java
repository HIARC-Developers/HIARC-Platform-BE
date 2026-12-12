package com.hiarc.hiarc.domain.rating.application;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.dto.response.MemberRatingInfoResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminRatingService {

    private final MemberV3Repository memberV3Repository;

    /**
     * 회원 한 명의 레이팅.
     *
     * <p>회원은 새 회원 번호나 solved.ac 핸들로 찾는다. 찾은 회원의 레이팅은 #197 이 {@code rating_v3} 를 만들기 전까지 없으므로
     * {@code RATING_NOT_FOUND} 다. 구 {@code rating_v2} 는 구 회원의 것이라 핸들이 같아도 새 회원에게 이어 붙이지 않는다.
     */
    @Transactional(readOnly = true)
    public MemberRatingInfoResponse getMemberRating(Long memberId, String handle) {
        findMember(memberId, handle);
        throw new GeneralException(ErrorStatus.RATING_NOT_FOUND);
    }

    private MemberV3 findMember(Long memberId, String handle) {
        if (memberId != null) {
            return memberV3Repository
                    .findById(memberId)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        }
        if (handle != null) {
            return memberV3Repository
                    .findByHandleIgnoreCase(handle)
                    .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        }
        throw new GeneralException(ErrorStatus.BAD_REQUEST);
    }
}
