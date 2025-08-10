package com.hiarc.hiarc.global.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.concurrent.TimeUnit;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CacheConfig {

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        // "attendanceCodes" 라는 이름의 캐시를 설정
        // 캐시에 데이터가 쓰여진 후 10분이 지나면 자동으로 제거됨
        cacheManager.setCaffeine(
                Caffeine.newBuilder().expireAfterWrite(10, TimeUnit.MINUTES).maximumSize(1000)); // 캐시에 저장될 최대 아이템 수
        return cacheManager;
    }
}
