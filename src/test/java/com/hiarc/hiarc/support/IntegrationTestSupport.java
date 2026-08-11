package com.hiarc.hiarc.support;

import com.hiarc.hiarc.global.aws.LambdaService;
import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.boj.BojService;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
import com.hiarc.hiarc.global.mail.MailSender;
import com.hiarc.hiarc.global.redis.RefreshTokenRedisService;
import com.hiarc.hiarc.global.redis.SignupDraftRedisService;
import com.hiarc.hiarc.global.solvedac.SolvedAcService;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 통합 테스트 공통 베이스.
 *
 * <p>{@code test} resources 의 {@code application.yml} 이 {@code spring.profiles.active: local} 을 강제하므로
 * {@link com.hiarc.hiarc.global.config.LocalWebSecurityConfig} (permitAll) 가 활성화되고 H2 인메모리 DB 가 사용된다.
 * 외부 연동(AWS Lambda/S3, BOJ, solved.ac 크롤링, Redis, SMTP)은 실제 호출을 막기 위해 일괄 {@code @MockitoBean} 으로 대체한다.
 *
 * <p>주의: {@code @ActiveProfiles} 를 지정하지 않는다 — {@code test}/{@code prod} 프로필은 배포용이며 datasource 그룹과 묶여
 * {@code POSTGRESQL_*} 환경변수를 요구해 컨텍스트 로드가 즉시 실패한다.
 *
 * <p>비동기 실행은 {@code app.async.enabled=false} + {@link TestSyncExecutorConfig} 조합으로 동기 치환된다 —
 * {@code @ApplicationModuleListener} 핸들러가 결정적으로 실행된다.
 */
@SpringBootTest(properties = "app.async.enabled=false")
@AutoConfigureMockMvc
@Transactional
@Import(TestSyncExecutorConfig.class)
public abstract class IntegrationTestSupport {

    @org.springframework.beans.factory.annotation.Autowired
    protected MockMvc mockMvc;

    @MockitoBean
    protected LambdaService lambdaService;

    @MockitoBean
    protected S3Service s3Service;

    @MockitoBean
    protected BojService bojService;

    @MockitoBean
    protected SolvedAcService solvedAcService;

    @MockitoBean
    protected RefreshTokenRedisService refreshTokenRedisService;

    @MockitoBean
    protected SignupDraftRedisService signupDraftRedisService;

    @MockitoBean
    protected MailSender mailSender;

    /**
     * LinearSolve 파트너 API 경계. {@code @HttpExchange} 프록시 빈은 그대로 두고 이 파사드만 대체한다 — 프록시가 남아 있어야 {@link
     * com.hiarc.hiarc.global.linearsolve.LinearSolveClientWiringTest} 가 배선을 검증할 수 있다.
     */
    @MockitoBean
    protected LinearSolvePartnerService linearSolvePartnerService;
}
