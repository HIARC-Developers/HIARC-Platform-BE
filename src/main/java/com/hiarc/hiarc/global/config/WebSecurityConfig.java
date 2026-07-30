package com.hiarc.hiarc.global.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiarc.hiarc.global.common.apiPayload.ApiResponse;
import com.hiarc.hiarc.global.common.apiPayload.code.BaseErrorCode;
import com.hiarc.hiarc.global.common.apiPayload.code.status.ErrorStatus;
import com.hiarc.hiarc.global.security.jwt.JwtAuthenticationFilter;
import com.hiarc.hiarc.global.security.jwt.JwtExceptionFilter;
import com.hiarc.hiarc.global.security.oauth2.CookieOAuth2AuthorizationRequestRepository;
import com.hiarc.hiarc.global.security.oauth2.CustomOAuth2AuthorizationRequestResolver;
import com.hiarc.hiarc.global.security.oauth2.CustomOAuth2SuccessHandler;
import com.hiarc.hiarc.global.security.oauth2.CustomOAuth2UserService;
import com.hiarc.hiarc.global.security.oauth2.CustomOidcUserService;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Slf4j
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

    private final CustomOAuth2UserService customOAuth2UserService;
    private final CustomOidcUserService customOidcUserService;
    private final CustomOAuth2SuccessHandler customOAuthSuccessHandler;
    private final JwtExceptionFilter jwtExceptionFilter;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;
    private final ClientRegistrationRepository clientRegistrationRepository;
    private final CookieOAuth2AuthorizationRequestRepository cookieAuthorizationRequestRepository;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .cors(corsConfigurer -> corsConfigurer.configurationSource(corsConfigurationSource()))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2Login(
                        // openid 스코프가 들어가면 principal 이 OidcUser 로 바뀌어 userService 경로는 타지 않는다.
                        // 전환기에는 두 경로를 모두 배선해 두고, Google registration 이 사라지는 M2-5 에서 userService 를 걷어낸다.
                        oauth2 -> oauth2.userInfoEndpoint(userinfo -> userinfo.userService(customOAuth2UserService)
                                        .oidcUserService(customOidcUserService))
                                .successHandler(customOAuthSuccessHandler)
                                .authorizationEndpoint(authorization -> authorization
                                        .authorizationRequestResolver(
                                                customOAuth2AuthorizationRequestResolver(clientRegistrationRepository))
                                        // STATELESS 세션이라 기본 세션 저장소를 쓸 수 없다 — PKCE code_verifier·state 를 쿠키로 보존한다.
                                        .authorizationRequestRepository(cookieAuthorizationRequestRepository)))
                .authorizeHttpRequests(authorize -> authorize
                        // OPTIONS 요청 명시적 허용 (CORS preflight)
                        .requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()

                        // 관리자 전용 API - ADMIN 권한 필요
                        .requestMatchers("/admin/**")
                        .hasRole("ADMIN")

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
                        .requestMatchers("members/me/**")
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
                        .accessDeniedHandler(accessDeniedHandler())
                        .authenticationEntryPoint(authenticationEntryPoint()))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtExceptionFilter, JwtAuthenticationFilter.class)
                .build();
    }

    @Bean
    public CustomOAuth2AuthorizationRequestResolver customOAuth2AuthorizationRequestResolver(
            ClientRegistrationRepository clientRegistrationRepository) {
        return new CustomOAuth2AuthorizationRequestResolver(clientRegistrationRepository);
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return new AccessDeniedHandler() {
            @Override
            public void handle(
                    HttpServletRequest request,
                    HttpServletResponse response,
                    AccessDeniedException accessDeniedException)
                    throws IOException, ServletException {
                // GlobalExceptionHandler와 동일한 로직
                String requestInfo = String.format("[%s] %s", request.getMethod(), request.getRequestURI());

                // 로그 기록 (GlobalExceptionHandler와 동일한 형식)
                log.warn("AccessDeniedException 발생: {} - message={}", requestInfo, accessDeniedException.getMessage());

                // ApiResponse 형식으로 응답 (GlobalExceptionHandler와 동일한 형식)
                BaseErrorCode errorCode = ErrorStatus.FORBIDDEN;
                ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);

                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");

                String jsonResponse = objectMapper.writeValueAsString(errorResponse);
                response.getWriter().write(jsonResponse);
            }
        };
    }

    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint() {
        return new AuthenticationEntryPoint() {
            @Override
            public void commence(
                    HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
                    throws IOException, ServletException {
                // GlobalExceptionHandler와 동일한 로직
                String requestInfo = String.format("[%s] %s", request.getMethod(), request.getRequestURI());

                // 로그 기록 (GlobalExceptionHandler와 동일한 형식)
                log.warn("AuthenticationException 발생: {} - message={}", requestInfo, authException.getMessage());

                // ApiResponse 형식으로 응답 (GlobalExceptionHandler와 동일한 형식)
                BaseErrorCode errorCode = ErrorStatus.JWT_TOKEN_MISSING;
                ApiResponse<Void> errorResponse = ApiResponse.of(errorCode, null);

                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");

                String jsonResponse = objectMapper.writeValueAsString(errorResponse);
                response.getWriter().write(jsonResponse);
            }
        };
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

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
