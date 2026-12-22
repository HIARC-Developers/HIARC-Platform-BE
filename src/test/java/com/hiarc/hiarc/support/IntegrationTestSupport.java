package com.hiarc.hiarc.support;

import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.mail.MailSender;
import com.hiarc.hiarc.global.redis.EmailVerificationRedisService;
import com.hiarc.hiarc.global.redis.RefreshTokenRedisService;
import com.hiarc.hiarc.global.redis.SignupDraftRedisService;
import com.hiarc.hiarc.global.solvedac.SolvedAcFacade;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@code @ActiveProfiles} 지정 금지. 목·프로퍼티는 가능하면 하위 클래스가 아니라 여기에 추가(이유는 .claude/TESTING.md 주의사항 참고).
 * redis·mail 헬스 인디케이터는 테스트 환경에 서버가 없어 항상 DOWN(503)이라 끔. 운영에서는 끄지 않음
 */
@SpringBootTest(
        properties = {
            "app.async.enabled=false",
            "management.health.redis.enabled=false",
            "management.health.mail.enabled=false"
        })
@AutoConfigureMockMvc
@Transactional
@Import(TestSyncExecutorConfig.class)
public abstract class IntegrationTestSupport {

    @org.springframework.beans.factory.annotation.Autowired
    protected MockMvc mockMvc;

    @MockitoBean
    protected S3Service s3Service;

    @MockitoBean
    protected RefreshTokenRedisService refreshTokenRedisService;

    @MockitoBean
    protected SignupDraftRedisService signupDraftRedisService;

    @MockitoBean
    protected EmailVerificationRedisService emailVerificationRedisService;

    @MockitoBean
    protected MailSender mailSender;

    /** 프록시 빈을 남겨 두어야 {@code SolvedAcClientWiringTest} 가 배선을 검증할 수 있어 파사드만 대체 */
    @MockitoBean
    protected SolvedAcFacade solvedAcFacade;
}
