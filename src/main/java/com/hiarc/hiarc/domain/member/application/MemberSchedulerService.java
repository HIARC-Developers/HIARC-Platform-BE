package com.hiarc.hiarc.domain.member.application;

import com.hiarc.hiarc.domain.common.role.MemberRole;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberSchedulerService {

    private final MemberRepository memberRepository;

    @Scheduled(cron = "0 0 0 1 3,9 *")
    @Transactional
    public void updateRegularMembersToAssociate() {
        log.info("[학기 시작] Regular 회원 -> Associate 회원으로 변경합니다.");

        try {
            // Regular 회원 수 조회
            long regularMemberCount =
                    memberRepository.findByMemberRole(MemberRole.REGULAR).size();

            if (regularMemberCount == 0) {
                log.info("변경할 Regular 회원이 없습니다.");
                return;
            }

            // Regular 회원들을 Associate로 일괄 변경
            int updatedCount = memberRepository.updateMemberRoleByRole(MemberRole.REGULAR, MemberRole.ASSOCIATE);

            log.info("Regular 회원 {}명이 Associate로 성공적으로 변경되었습니다.", updatedCount);

        } catch (Exception e) {
            log.error("Regular 회원들을 Associate로 변경하는 중 오류가 발생했습니다.", e);
        }
    }
}
