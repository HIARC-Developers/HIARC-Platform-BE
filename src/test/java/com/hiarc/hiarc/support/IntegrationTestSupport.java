package com.hiarc.hiarc.support;

import com.hiarc.hiarc.global.aws.S3Service;
import com.hiarc.hiarc.global.linearsolve.LinearSolvePartnerService;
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
 * 통합 테스트 공통 베이스.
 *
 * <p>{@code test} resources 의 {@code application.yml} 이 {@code spring.profiles.active: local} 을 강제하므로
 * {@link com.hiarc.hiarc.global.config.LocalWebSecurityConfig} (permitAll) 가 활성화되고 H2 인메모리 DB 가 사용된다.
 * 외부 연동(AWS S3, LinearSolve 파트너 API, solved.ac API, Redis, SMTP)은 실제 호출을 막기 위해 일괄 {@code @MockitoBean} 으로 대체한다.
 *
 * <p>주의: {@code @ActiveProfiles} 를 지정하지 않는다 — {@code test}/{@code prod} 프로필은 배포용이며 datasource 그룹과 묶여
 * {@code POSTGRESQL_*} 환경변수를 요구해 컨텍스트 로드가 즉시 실패한다.
 *
 * <p>비동기 실행은 {@code app.async.enabled=false} + {@link TestSyncExecutorConfig} 조합으로 동기 치환된다 —
 * {@code @ApplicationModuleListener} 핸들러가 결정적으로 실행된다.
 *
 * <p>redis·mail 헬스 인디케이터는 끈다. 테스트 환경에는 Redis 가 없고 SMTP 는 도달 불가능한 더미(localhost:3025)라 두 인디케이터가
 * 항상 DOWN 이고, 그러면 {@code /actuator/health} 의 전체 상태도 DOWN(503)이 된다. 운영에서는 끄지 않는다
 * ({@link com.hiarc.hiarc.global.actuator.HealthEndpointTest}).
 *
 * <p><b>컨텍스트 공유</b>: 이 클래스를 상속한 테스트는 Spring 컨텍스트 하나를 함께 쓴다. 하위 클래스에 {@code @MockitoBean},
 * {@code @TestPropertySource}, {@code @DirtiesContext} 를 두면 컨텍스트 캐시 키가 달라져 컨텍스트를 하나 더 띄운다. 목이나
 * 프로퍼티가 필요하면 다른 테스트의 동작을 바꾸지 않는 한 여기에 둔다. 목은 테스트마다 초기화되므로 스텁은 각 테스트에서 건다.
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

    /** 이메일 인증 코드 저장소. 스텁은 {@code EmailVerificationIntegrationTest} 가 건다. */
    @MockitoBean
    protected EmailVerificationRedisService emailVerificationRedisService;

    @MockitoBean
    protected MailSender mailSender;

    /**
     * LinearSolve 파트너 API 경계. {@code @HttpExchange} 프록시 빈은 그대로 두고 이 파사드만 대체한다 — 프록시가 남아 있어야 {@link
     * com.hiarc.hiarc.global.linearsolve.LinearSolveClientWiringTest} 가 배선을 검증할 수 있다.
     */
    @MockitoBean
    protected LinearSolvePartnerService linearSolvePartnerService;

    /**
     * solved.ac API 경계. LinearSolve 와 같은 이유로 프록시 빈은 두고 파사드만 대체한다 — {@link
     * com.hiarc.hiarc.global.solvedac.SolvedAcClientWiringTest} 가 배선을 검증한다.
     */
    @MockitoBean
    protected SolvedAcFacade solvedAcFacade;
}
