package com.hiarc.Hiting.domain.auth.service;

import com.hiarc.Hiting.domain.admin.entity.Students;
import com.hiarc.Hiting.domain.admin.repository.StudentRepository;
import com.hiarc.Hiting.global.properties.JwtProperties;
import com.hiarc.Hiting.global.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

@Service
@RequiredArgsConstructor
public class JwtService {

    private final JwtProvider jwtProvider;
    private final JwtProperties jwtProperties;
    private final StudentRepository studentRepository;
    private final RedisTemplate<String, String> redisTemplate;

    @Transactional(readOnly = true)
    public String createAccessToken(String handle) {
        Students student = studentRepository.findByHandle(handle)
                .orElseThrow(() -> new RuntimeException("Student not found")); // 수정필요
        return jwtProvider.generateAccessToken(handle, student.getRole());
    }

    // RTR 적용으로 AT, RT 둘다 발급받을 시 studentRepository 두번 참조, 로직 개선 필요
    @Transactional(readOnly = true)
    public String createRefreshToken(String handle) {
        Students student = studentRepository.findByHandle(handle)
                .orElseThrow(() -> new RuntimeException("Student not found")); // 수정필요
        String refreshToken = jwtProvider.generateRefreshToken(handle);
        redisTemplate.opsForValue().set(
                handle,
                refreshToken,
                jwtProperties.refreshTokenExpTime(),
                TimeUnit.SECONDS
        );
        return refreshToken;
    }
}
