package com.hiarc.hiarc.support;

import java.util.concurrent.Executor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * {@code @Async}·{@code @ApplicationModuleListener} 를 호출 스레드에서 동기 실행. {@code app.async.enabled=false} 와 함께 사용 필수.
 * 운영 {@code AsyncConfig} 가 살아 있으면 AsyncConfigurer 가 2개가 되어 컨텍스트 로드 실패
 */
@TestConfiguration
@EnableAsync
public class TestSyncExecutorConfig implements AsyncConfigurer {

    @Override
    public Executor getAsyncExecutor() {
        return new SyncTaskExecutor();
    }
}
