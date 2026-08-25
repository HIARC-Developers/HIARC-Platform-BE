package com.hiarc.hiarc.global.config;

import com.hiarc.hiarc.global.common.exception.GlobalAsyncExceptionHandler;
import java.util.concurrent.Executor;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * 운영용 비동기 실행 설정. AsyncConfigurer 구현체라 {@code @Primary} 빈만으로는 치환이 불가하므로, 통합 테스트는
 * {@code app.async.enabled=false}로 이 설정을 통째로 끄고 TestSyncExecutorConfig(동기 실행)를 대신 사용한다.
 */
@Configuration
@EnableAsync
@ConditionalOnProperty(name = "app.async.enabled", havingValue = "true", matchIfMissing = true)
public class AsyncConfig implements AsyncConfigurer {

    // 비동기 작업이 많아지면 분리 필요
    @Override
    public Executor getAsyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1); // 비동기 작업용 상시 스레드 수
        executor.setMaxPoolSize(3); // 비동기 작업용 최대 스레드 수
        executor.setQueueCapacity(10); // 비동기 작업 대기 큐 크기
        executor.setThreadNamePrefix("Async-");
        executor.initialize();
        return executor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return new GlobalAsyncExceptionHandler();
    }
}
