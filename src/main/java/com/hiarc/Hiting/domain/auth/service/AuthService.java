package com.hiarc.Hiting.domain.auth.service;

import com.hiarc.Hiting.domain.admin.entity.Students;
import com.hiarc.Hiting.domain.admin.repository.StudentRepository;
import com.hiarc.Hiting.domain.auth.dto.LoginRequest;
import com.hiarc.Hiting.domain.auth.dto.LoginResponse;
import com.hiarc.Hiting.global.properties.JwtProperties;
import com.hiarc.Hiting.global.security.CookieProvider;
import com.hiarc.Hiting.global.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final CookieProvider cookieProvider;
    private final JwtProvider jwtProvider;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final StudentRepository studentRepository;
    private final BCryptPasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        final String handle = request.handle();
        final String password = request.password();

        Students student = studentRepository.findByHandle(handle)
                .orElseThrow(() -> new RuntimeException("Student not found"));

        if (!passwordEncoder.matches(password, student.getPassword())) {
            throw new RuntimeException("Wrong password");
        }

        //AuthService의 login과 중복 로직.
        String accessToken = jwtService.createAccessToken(handle);
        String refreshToken = jwtService.createRefreshToken(handle);
        ResponseCookie accessTokenCookie =
                cookieProvider.generateCookie("access", accessToken, jwtProperties.accessTokenExpTime());
        ResponseCookie refreshTokenCookie =
                cookieProvider.generateCookie("refresh", refreshToken, jwtProperties.refreshTokenExpTime());

        return LoginResponse.from(accessTokenCookie, refreshTokenCookie);
    }
}
