package com.hiarc.hiarc.domain.auth.application;

import com.hiarc.hiarc.domain.auth.domain.service.HongikEmailPolicy;
import com.hiarc.hiarc.domain.auth.dto.request.EmailVerificationConfirmRequest;
import com.hiarc.hiarc.domain.auth.dto.request.EmailVerificationSendRequest;
import com.hiarc.hiarc.domain.member.dao.MemberRepository;
import com.hiarc.hiarc.domain.member.domain.Member;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.mail.EmailVerificationMailFactory;
import com.hiarc.hiarc.global.mail.MailSender;
import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import com.hiarc.hiarc.global.redis.EmailVerificationRedisService;
import com.hiarc.hiarc.global.util.MemberUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 홍익대 이메일 인증 2단계(발송·검증).
 *
 * <p>LinearSolve 는 이메일 클레임도, 학교 소속 인증도 주지 않는다. 그래서 이 인증이 <b>이메일 확보와 소속 검증을 동시에</b> 수행한다 — 통과 기준을 넓히는
 * 변경은 곧 학회원 자격 검증을 무르게 만든다.
 *
 * <p>무차별 대입 방어는 4중이다: 6자리 코드 + 5분 TTL + 시도 5회 + 재발송 쿨다운 60초 + 일일 10회 상한.
 */
@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final MemberUtil memberUtil;
    private final MemberRepository memberRepository;
    private final HongikEmailPolicy hongikEmailPolicy;
    private final EmailVerificationRedisService emailVerificationRedisService;
    private final EmailVerificationMailFactory mailFactory;
    private final MailSender mailSender;
    private final EmailVerificationProperties properties;

    /** 발송은 동기다 — 실패하면 코드만 남고 메일은 오지 않는 상태가 생기지 않도록 그 자리에서 알린다. */
    @Transactional(readOnly = true)
    public void sendVerificationCode(EmailVerificationSendRequest request) {
        Long memberId = currentMemberId();
        String email = hongikEmailPolicy.normalize(request.email());

        if (!hongikEmailPolicy.isAllowed(email)) {
            throw new GeneralException(ErrorStatus.EMAIL_DOMAIN_NOT_ALLOWED);
        }
        if (emailVerificationRedisService.isCoolingDown(memberId)) {
            throw new GeneralException(ErrorStatus.EMAIL_VERIFICATION_COOLDOWN);
        }
        if (emailVerificationRedisService.getDailyCount(memberId) >= properties.dailyLimit()) {
            throw new GeneralException(ErrorStatus.EMAIL_VERIFICATION_DAILY_LIMIT);
        }
        validateEmailNotTakenByOthers(email, memberId);

        String code = emailVerificationRedisService.generateCode();
        emailVerificationRedisService.saveCode(memberId, email, code);
        emailVerificationRedisService.startCooldown(memberId);
        emailVerificationRedisService.increaseDailyCount(memberId);

        mailSender.send(email, mailFactory.subject(), mailFactory.body(code));
    }

    @Transactional
    public void confirmVerificationCode(EmailVerificationConfirmRequest request) {
        Long memberId = currentMemberId();
        String email = hongikEmailPolicy.normalize(request.email());

        String entry = emailVerificationRedisService
                .getCodeEntry(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.EMAIL_VERIFICATION_CODE_NOT_FOUND));

        // 시도 횟수를 먼저 올린 뒤 상한을 본다 — 대조 실패로 빠져나가는 경로에서도 카운터가 반드시 증가해야 한다.
        long attempts = emailVerificationRedisService.increaseAttempt(memberId);
        if (attempts > properties.maxAttempts()) {
            emailVerificationRedisService.clearCode(memberId);
            throw new GeneralException(ErrorStatus.EMAIL_VERIFICATION_ATTEMPT_EXCEEDED);
        }

        // 저장 형식은 {정규화이메일}:{코드} — 코드를 발급받은 주소와 검증 요청 주소가 같아야 통과한다.
        if (!entry.equals(email + ":" + request.code())) {
            throw new GeneralException(ErrorStatus.EMAIL_VERIFICATION_CODE_MISMATCH);
        }

        // 발송 시점과 검증 시점 사이에 다른 회원이 같은 주소를 인증했을 수 있어 한 번 더 본다.
        validateEmailNotTakenByOthers(email, memberId);

        Member member = memberRepository
                .findById(memberId)
                .orElseThrow(() -> new GeneralException(ErrorStatus.MEMBER_NOT_FOUND));
        member.verifyEmail(email);

        emailVerificationRedisService.clearCode(memberId);
    }

    private Long currentMemberId() {
        return memberUtil.getCurrentMemberId().orElseThrow(() -> new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));
    }

    private void validateEmailNotTakenByOthers(String email, Long memberId) {
        memberRepository.findByEmail(email).ifPresent(owner -> {
            if (!memberId.equals(owner.getId())) {
                throw new GeneralException(ErrorStatus.EMAIL_ALREADY_REGISTERED);
            }
        });
    }
}
