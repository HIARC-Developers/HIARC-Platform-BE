package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.global.security.handler.JsonAccessDeniedHandler;
import com.hiarc.hiarc.global.security.handler.JsonAuthenticationEntryPoint;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFilter;
import com.hiarc.hiarc.global.security.oauth2.CookieOAuth2AuthorizationRequestRepository;
import com.hiarc.hiarc.global.security.oauth2.CustomOAuth2AuthorizationRequestResolver;
import com.hiarc.hiarc.global.security.oauth2.CustomOAuth2SuccessHandler;
import com.hiarc.hiarc.global.security.oauth2.DiscardingOAuth2AuthorizedClientRepository;
import com.hiarc.hiarc.global.security.oauth2.SolvedAcOAuth2UserService;
import jakarta.servlet.DispatcherType;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@Profile("!local")
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class WebSecurityConfig {

    /**
     * 프론트엔드 오리진 허용목록.
     *
     * <p>CORS 설정과 로그인 후 복귀 주소({@code target_url}) 검증이 <b>같은 목록</b>을 봐야 한다 — 한쪽만 넓히면 열린 리다이렉트가 생긴다. {@code
     * *} 와일드카드는 {@code PatternMatchUtils.simpleMatch} 규칙을 따르며, 검증 측은 경로를 제거한 origin 문자열만 비교한다.
     */
    public static final List<String> ALLOWED_FRONTEND_ORIGIN_PATTERNS = List.of(
            "http://localhost:3000",
            "https://localhost:3000",
            "http://localhost:5173",
            "https://localhost:5173",
            "https://hiarc-official.com",
            "https://*.hiarc-official.com",
            "https://local.test.hiarc-official.com:3000");

    private final SolvedAcOAuth2UserService solvedAcOAuth2UserService;
    private final CustomOAuth2SuccessHandler customOAuthSuccessHandler;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final CustomOAuth2AuthorizationRequestResolver customOAuth2AuthorizationRequestResolver;
    private final CookieOAuth2AuthorizationRequestRepository cookieAuthorizationRequestRepository;
    private final JsonAccessDeniedHandler jsonAccessDeniedHandler;
    private final JsonAuthenticationEntryPoint jsonAuthenticationEntryPoint;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .cors(corsConfigurer -> corsConfigurer.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2Login(
                        // solved.ac 는 OIDC 가 아니라(openid 스코프 없음) 사용자 정보는 OAuth2UserService 경로로 받는다.
                        oauth2 -> oauth2.userInfoEndpoint(userinfo -> userinfo.userService(solvedAcOAuth2UserService))
                                // 사용자 토큰은 /me 한 번에만 쓰고 보관하지 않는다.
                                .authorizedClientRepository(new DiscardingOAuth2AuthorizedClientRepository())
                                .successHandler(customOAuthSuccessHandler)
                                .authorizationEndpoint(authorization -> authorization
                                        .authorizationRequestResolver(customOAuth2AuthorizationRequestResolver)
                                        // STATELESS 세션이라 기본 세션 저장소를 쓸 수 없다 — PKCE code_verifier·state 를 쿠키로 보존한다.
                                        .authorizationRequestRepository(cookieAuthorizationRequestRepository)))
                .authorizeHttpRequests(authorize -> authorize
                        // 에러 디스패치(/error 포워드) 허용. JwtAuthenticationFilter 는 OncePerRequestFilter
                        // 기본값대로 ERROR 디스패치를 건너뛰어 컨텍스트가 항상 비므로, 여기서 막으면 모든
                        // 미처리 에러(404·500 등)가 인증 여부와 무관하게 401 로 둔갑한다. REQUEST 디스패치로
                        // /error 를 직접 치는 경우는 이 매처에 걸리지 않아 anyRequest 규칙을 그대로 따른다.
                        .dispatcherTypeMatchers(DispatcherType.ERROR)
                        .permitAll()

                        // OPTIONS 요청 명시적 허용 (CORS preflight)
                        .requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()

                        // 관리자 전용 API - ADMIN 권한 필요
                        .requestMatchers("/admin/**")
                        .hasRole("ADMIN")

                        // 헬스체크 - 공개 (로드밸런서·배포 스크립트가 인증 없이 호출한다)
                        // 다른 actuator 경로는 열지 않는다. application.yml 이 노출 자체를 health 하나로 제한한다.
                        .requestMatchers("/actuator/health")
                        .permitAll()

                        // Swagger, OAuth2 - 공개
                        .requestMatchers(
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-resources/**", "/oauth2/**", "/login/**")
                        .permitAll()

                        // Announcement API
                        .requestMatchers("/announcements/**")
                        .permitAll()

                        // Auth API
                        .requestMatchers("/auth/**")
                        .hasAnyRole("GUEST", "ASSOCIATE", "REGULAR", "ADMIN")

                        // Award API
                        .requestMatchers("/awards")
                        .permitAll()
                        .requestMatchers(HttpMethod.POST, "/awards/me")
                        .hasAnyRole("REGULAR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/awards/me")
                        .hasAnyRole("ASSOCIATE", "REGULAR", "ADMIN")
                        .requestMatchers("/awards/**")
                        .hasAnyRole("ASSOCIATE", "REGULAR", "ADMIN")

                        // Member API
                        .requestMatchers("/members/my-signup-info")
                        .hasAnyRole("GUEST", "ASSOCIATE", "REGULAR", "ADMIN")
                        .requestMatchers("/members/me/**")
                        .hasAnyRole("ASSOCIATE", "REGULAR", "ADMIN")
                        .requestMatchers("/members/**")
                        .hasAnyRole("REGULAR", "ADMIN")

                        // Rating API
                        .requestMatchers("/rating/**")
                        .permitAll()

                        // Recruitment API
                        .requestMatchers("/recruitment/**")
                        .hasAnyRole("GUEST", "ASSOCIATE", "REGULAR", "ADMIN")

                        // Schedule API
                        .requestMatchers("/schedule/**")
                        .permitAll()

                        // Semester API
                        .requestMatchers("/semesters/**")
                        .permitAll()

                        // Study API - Method 레벨에서 검증
                        .requestMatchers("/studies/**")
                        .permitAll()

                        // 기타 모든 요청 - 인증 필요
                        .anyRequest()
                        .authenticated())
                .exceptionHandling(exceptionHandling -> exceptionHandling
                        .accessDeniedHandler(jsonAccessDeniedHandler)
                        .authenticationEntryPoint(jsonAuthenticationEntryPoint))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowCredentials(true); // 자격 증명 요청 허용
        configuration.setAllowedOriginPatterns(ALLOWED_FRONTEND_ORIGIN_PATTERNS); // 클라이언트 오리진 허용
        configuration.addAllowedHeader("*"); // 클라이언트의 모든 헤더 허용
        configuration.addAllowedMethod("*"); // 클라이언트의 모든 http 메서드 허용
        configuration.addExposedHeader("Set-Cookie"); // 서버가 노출할 헤더 설정
        configuration.setMaxAge(3600L); // 클라이언트의 Preflight 요청 캐싱 시간 설정 (1시간)

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration); // 모든 경로에 configuration 적용
        return source;
    }
}
