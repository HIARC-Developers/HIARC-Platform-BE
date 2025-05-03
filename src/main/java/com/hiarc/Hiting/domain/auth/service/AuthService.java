package com.hiarc.Hiting.domain.auth.service;

import com.hiarc.Hiting.domain.admin.entity.Students;
import com.hiarc.Hiting.domain.admin.repository.StudentRepository;
import com.hiarc.Hiting.domain.auth.dto.LoginRequest;
import com.hiarc.Hiting.domain.auth.dto.LoginResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final JwtService jwtService;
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

        String accessToken = jwtService.createAccessToken(handle);

        return LoginResponse.from(accessToken);
    }
}
