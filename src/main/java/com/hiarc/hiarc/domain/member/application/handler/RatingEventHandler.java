package com.hiarc.hiarc.domain.member.application.handler;

import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.domain.rating.domain.event.MemberHandleExpiredEvent;
import java.time.OffsetDateTime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * 재시도로 여러 번 실행돼도 같은 결과로 수렴(멱등). 회원을 다시 읽어 그사이 핸들이 바뀌었으면 건너뛰고,
 * 이미 낡았다고 표시된 회원은 처음 표시한 시각을 유지
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingEventHandler {

    private final MemberV3Repository memberV3Repository;

    /** solved.ac 가 핸들을 모른다고 답한 회원. 다음 로그인에서 새 핸들을 받을 때까지 핸들 재확인 대상으로 표시 */
    @ApplicationModuleListener
    public void handleMemberHandleExpired(MemberHandleExpiredEvent event) {
        MemberV3 member = memberV3Repository.findById(event.memberV3Id()).orElse(null);
        if (member == null) {
            log.warn("[RatingEventHandler] 회원 {}를 찾을 수 없어 핸들 만료를 건너뜁니다.", event.memberV3Id());
            return;
        }
        if (member.getHandle() == null || !member.getHandle().equalsIgnoreCase(event.handle())) {
            log.info("[RatingEventHandler] 회원 {}의 핸들이 그사이 바뀌어 핸들 만료를 건너뜁니다.", event.memberV3Id());
            return;
        }
        member.markHandleStale(OffsetDateTime.now());
        log.info("[RatingEventHandler] 회원 {}의 핸들 {}을 다시 확인해야 하는 핸들로 표시했습니다.", member.getId(), event.handle());
    }
}
