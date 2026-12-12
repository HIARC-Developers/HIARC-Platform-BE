package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.member.domain.SolvedAcMemberInfo;
import com.hiarc.hiarc.domain.member.domain.service.SolvedAcIdentityResolver;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberV3Service {

    private final MemberV3Repository memberV3Repository;
    private final SolvedAcIdentityResolver solvedAcIdentityResolver;

    /**
     * solved.ac 로그인으로 회원을 찾거나 만든다. 규칙은 {@link SolvedAcIdentityResolver} 에 있고 여기서는 조회와 저장만 한다.
     *
     * <p>핸들을 비우는 UPDATE 는 곧바로 flush 한다. {@code ux_member_v3_handle} 은 문장마다 검사되는데, 새 회원 INSERT 는 IDENTITY
     * 라 저장 즉시 나가고, 기존 회원 둘의 UPDATE 순서는 영속성 컨텍스트에 올라온 순서를 따르기 때문이다.
     */
    @Transactional
    public MemberV3 fetchOrCreateFromSolvedAc(SolvedAcMemberInfo info) {
        solvedAcIdentityResolver
                .releaseHandleHeldByOthers(
                        info, memberV3Repository.findByHandleIgnoreCase(info.handle()), OffsetDateTime.now())
                .ifPresent(released -> {
                    log.info(
                            "solved.ac 핸들 이동: handle={}, releasedMemberId={}, claimingSolvedAcUserId={}",
                            info.handle(),
                            released.getId(),
                            info.solvedAcUserId());
                    memberV3Repository.flush();
                });

        MemberV3 member =
                solvedAcIdentityResolver.claim(info, memberV3Repository.findBySolvedAcUserId(info.solvedAcUserId()));
        return memberV3Repository.save(member);
    }
}
