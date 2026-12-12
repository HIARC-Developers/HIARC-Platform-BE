package com.hiarc.hiarc.domain.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.hiarc.hiarc.domain.auth.domain.service.HongikEmailPolicy;
import com.hiarc.hiarc.domain.auth.dto.request.EmailVerificationConfirmRequest;
import com.hiarc.hiarc.domain.auth.dto.request.EmailVerificationSendRequest;
import com.hiarc.hiarc.domain.member.dao.MemberV3Repository;
import com.hiarc.hiarc.domain.member.domain.MemberV3;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.common.exception.GeneralException;
import com.hiarc.hiarc.global.mail.EmailVerificationMailFactory;
import com.hiarc.hiarc.global.mail.MailSender;
import com.hiarc.hiarc.global.properties.EmailVerificationProperties;
import com.hiarc.hiarc.global.redis.EmailVerificationRedisService;
import com.hiarc.hiarc.global.util.MemberUtil;
import com.hiarc.hiarc.support.fixture.MemberFixture;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * {@link EmailVerificationService} 단위 테스트.
 *
 * <p>이 인증이 이메일 확보와 학회 소속 검증을 동시에 맡으므로, 통과 경로 하나보다 <b>차단 경로</b>를 촘촘히 고정하는 데 무게를 둔다.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EmailVerificationServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final String EMAIL = "hong@mail.hongik.ac.kr";

    @Mock
    private MemberUtil memberUtil;

    @Mock
    private MemberV3Repository memberV3Repository;

    @Mock
    private EmailVerificationRedisService redisService;

    @Mock
    private MailSender mailSender;

    private final EmailVerificationProperties properties = new EmailVerificationProperties(
            300L, 60L, 5, 10, "no-reply@hiarc.test", List.of("mail.hongik.ac.kr", "g.hongik.ac.kr"));

    private EmailVerificationService service;

    @BeforeEach
    void setUp() {
        service = new EmailVerificationService(
                memberUtil,
                memberV3Repository,
                new HongikEmailPolicy(properties),
                redisService,
                new EmailVerificationMailFactory(properties),
                mailSender,
                properties);

        given(memberUtil.getCurrentMemberIdOrThrow()).willReturn(MEMBER_ID);
        given(redisService.generateCode()).willReturn("123456");
        given(redisService.isCoolingDown(MEMBER_ID)).willReturn(false);
        given(redisService.getDailyCount(MEMBER_ID)).willReturn(0L);
        given(memberV3Repository.findByEmail(anyString())).willReturn(Optional.empty());
    }

    private static BaseErrorCode codeOf(Throwable throwable) {
        return ((GeneralException) throwable).getCode();
    }

    @Nested
    @DisplayName("sendVerificationCode()")
    class Send {

        @Test
        @DisplayName("허용 도메인이면 코드를 저장하고 메일을 보낸다")
        void happyPath() {
            service.sendVerificationCode(new EmailVerificationSendRequest(EMAIL));

            verify(redisService).saveCode(MEMBER_ID, EMAIL, "123456");
            verify(redisService).startCooldown(MEMBER_ID);
            verify(redisService).increaseDailyCount(MEMBER_ID);
            verify(mailSender).send(eq(EMAIL), anyString(), org.mockito.ArgumentMatchers.contains("123456"));
        }

        @Test
        @DisplayName("대문자·공백이 섞인 주소도 정규화해서 저장한다")
        void normalizesEmail() {
            service.sendVerificationCode(new EmailVerificationSendRequest("  HONG@Mail.Hongik.AC.KR "));

            verify(redisService).saveCode(MEMBER_ID, EMAIL, "123456");
            verify(mailSender).send(eq(EMAIL), anyString(), anyString());
        }

        @Test
        @DisplayName("허용되지 않은 도메인이면 EMAIL_DOMAIN_NOT_ALLOWED")
        void rejectsDisallowedDomain() {
            assertThatThrownBy(
                            () -> service.sendVerificationCode(new EmailVerificationSendRequest("hong@hongik.ac.kr")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_DOMAIN_NOT_ALLOWED);

            verify(mailSender, never()).send(anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("쿨다운 중이면 EMAIL_VERIFICATION_COOLDOWN")
        void rejectsDuringCooldown() {
            given(redisService.isCoolingDown(MEMBER_ID)).willReturn(true);

            assertThatThrownBy(() -> service.sendVerificationCode(new EmailVerificationSendRequest(EMAIL)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_VERIFICATION_COOLDOWN);

            verify(mailSender, never()).send(anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("일일 상한에 도달하면 EMAIL_VERIFICATION_DAILY_LIMIT")
        void rejectsOverDailyLimit() {
            given(redisService.getDailyCount(MEMBER_ID)).willReturn(10L);

            assertThatThrownBy(() -> service.sendVerificationCode(new EmailVerificationSendRequest(EMAIL)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_VERIFICATION_DAILY_LIMIT);
        }

        @Test
        @DisplayName("다른 회원이 쓰는 이메일이면 EMAIL_ALREADY_REGISTERED")
        void rejectsEmailOwnedByOthers() {
            given(memberV3Repository.findByEmail(EMAIL)).willReturn(Optional.of(MemberFixture.regular(99L)));

            assertThatThrownBy(() -> service.sendVerificationCode(new EmailVerificationSendRequest(EMAIL)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_ALREADY_REGISTERED);
        }

        @Test
        @DisplayName("본인이 이미 쓰던 이메일이면 재발송을 허용한다")
        void allowsOwnEmail() {
            given(memberV3Repository.findByEmail(EMAIL)).willReturn(Optional.of(MemberFixture.regular(MEMBER_ID)));

            assertThatCode(() -> service.sendVerificationCode(new EmailVerificationSendRequest(EMAIL)))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("인증 정보가 없으면 JWT_TOKEN_MISSING")
        void rejectsAnonymous() {
            given(memberUtil.getCurrentMemberIdOrThrow())
                    .willThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(() -> service.sendVerificationCode(new EmailVerificationSendRequest(EMAIL)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);
        }
    }

    @Nested
    @DisplayName("confirmVerificationCode()")
    class Confirm {

        private MemberV3 member;

        @BeforeEach
        void prepareMember() {
            member = MemberFixture.guest(MEMBER_ID);
            ReflectionTestUtils.setField(member, "email", null);
            ReflectionTestUtils.setField(member, "emailVerifiedAt", null);
            given(memberV3Repository.findById(MEMBER_ID)).willReturn(Optional.of(member));
            given(redisService.increaseAttempt(MEMBER_ID)).willReturn(1L);
        }

        @Test
        @DisplayName("코드가 일치하면 이메일과 인증 시각을 기록하고 키를 정리한다")
        void happyPath() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.of(EMAIL + ":123456"));

            service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "123456"));

            assertThat(member.getEmail()).isEqualTo(EMAIL);
            assertThat(member.getEmailVerifiedAt()).isNotNull();
            verify(redisService).clearCode(MEMBER_ID);
        }

        @Test
        @DisplayName("코드가 없거나 만료면 EMAIL_VERIFICATION_CODE_NOT_FOUND")
        void rejectsMissingCode() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.empty());

            assertThatThrownBy(
                            () -> service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_VERIFICATION_CODE_NOT_FOUND);
        }

        @Test
        @DisplayName("코드가 다르면 EMAIL_VERIFICATION_CODE_MISMATCH 이고 시도 횟수는 증가한다")
        void rejectsMismatch() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.of(EMAIL + ":123456"));

            assertThatThrownBy(
                            () -> service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "999999")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_VERIFICATION_CODE_MISMATCH);

            verify(redisService).increaseAttempt(MEMBER_ID);
            assertThat(member.getEmailVerifiedAt()).isNull();
        }

        @Test
        @DisplayName("코드를 발급받은 주소와 다른 주소로는 검증되지 않는다")
        void rejectsDifferentEmail() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.of(EMAIL + ":123456"));

            assertThatThrownBy(() -> service.confirmVerificationCode(
                            new EmailVerificationConfirmRequest("other@g.hongik.ac.kr", "123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_VERIFICATION_CODE_MISMATCH);
        }

        @Test
        @DisplayName("시도 상한을 넘기면 EMAIL_VERIFICATION_ATTEMPT_EXCEEDED 이고 코드가 무효화된다")
        void rejectsOverAttemptLimit() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.of(EMAIL + ":123456"));
            given(redisService.increaseAttempt(MEMBER_ID)).willReturn(6L);

            assertThatThrownBy(
                            () -> service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_VERIFICATION_ATTEMPT_EXCEEDED);

            verify(redisService).clearCode(MEMBER_ID);
            assertThat(member.getEmailVerifiedAt()).isNull();
        }

        @Test
        @DisplayName("5회째 시도는 아직 허용된다 (경계)")
        void allowsFifthAttempt() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.of(EMAIL + ":123456"));
            given(redisService.increaseAttempt(MEMBER_ID)).willReturn(5L);

            assertThatCode(() -> service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "123456")))
                    .doesNotThrowAnyException();
        }

        @Test
        @DisplayName("검증 직전에 다른 회원이 같은 이메일을 선점했으면 EMAIL_ALREADY_REGISTERED")
        void rejectsEmailTakenMeanwhile() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.of(EMAIL + ":123456"));
            given(memberV3Repository.findByEmail(EMAIL)).willReturn(Optional.of(MemberFixture.regular(99L)));

            assertThatThrownBy(
                            () -> service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.EMAIL_ALREADY_REGISTERED);

            assertThat(member.getEmailVerifiedAt()).isNull();
        }

        @Test
        @DisplayName("회원이 없으면 MEMBER_NOT_FOUND")
        void rejectsMissingMember() {
            given(redisService.getCodeEntry(MEMBER_ID)).willReturn(Optional.of(EMAIL + ":123456"));
            given(memberV3Repository.findById(anyLong())).willReturn(Optional.empty());

            assertThatThrownBy(
                            () -> service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.MEMBER_NOT_FOUND);
        }

        @Test
        @DisplayName("인증 정보가 없으면 JWT_TOKEN_MISSING")
        void rejectsAnonymous() {
            given(memberUtil.getCurrentMemberIdOrThrow())
                    .willThrow(new GeneralException(ErrorStatus.JWT_TOKEN_MISSING));

            assertThatThrownBy(
                            () -> service.confirmVerificationCode(new EmailVerificationConfirmRequest(EMAIL, "123456")))
                    .isInstanceOf(GeneralException.class)
                    .extracting(EmailVerificationServiceTest::codeOf)
                    .isEqualTo(ErrorStatus.JWT_TOKEN_MISSING);

            verify(redisService, never()).clearCode(any());
        }
    }
}
