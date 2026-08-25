package com.hiarc.hiarc.support;

import java.util.concurrent.Executor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 통합 테스트용 동기 실행 설정.
 *
 * <p>{@code app.async.enabled=false}로 운영 {@code AsyncConfig}(AsyncConfigurer + @EnableAsync)가 통째로 꺼진
 * 상태에서, 이 설정이 {@code @EnableAsync}를 다시 켜고 {@link SyncTaskExecutor}를 공급한다. 그 결과
 * {@code @ApplicationModuleListener}·{@code @Async} 메서드가 호출 스레드에서 동기·결정적으로 실행된다.
 *
 * <p>주의: 운영 AsyncConfig가 살아 있는 컨텍스트에 이 설정을 함께 올리면 AsyncConfigurer가 2개가 되어 컨텍스트 로드가 실패한다 — 반드시
 * {@code app.async.enabled=false}와 함께 사용할 것 (IntegrationTestSupport가 묶어서 처리).
 */
@TestConfiguration
@EnableAsync
public class TestSyncExecutorConfig implements AsyncConfigurer {

    @Override
    public Executor getAsyncExecutor() {
        return new SyncTaskExecutor();
    }
}
