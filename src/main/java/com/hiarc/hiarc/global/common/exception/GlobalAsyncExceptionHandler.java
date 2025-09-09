package com.hiarc.hiarc.global.common.exception;

import java.lang.reflect.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;

@Slf4j
public class GlobalAsyncExceptionHandler implements AsyncUncaughtExceptionHandler {

    @Override
    public void handleUncaughtException(Throwable ex, Method method, Object... params) {
        String paramStr = java.util.Arrays.stream(params)
                .map(p -> p != null ? p.toString() : "null")
                .reduce((a, b) -> a + ", " + b)
                .orElse("");

        log.error("비동기 메서드 예외 발생 - 메서드: {}, 파라미터: {}, 메시지: {}", method.getName(), paramStr, ex.getMessage(), ex);
    }
}
