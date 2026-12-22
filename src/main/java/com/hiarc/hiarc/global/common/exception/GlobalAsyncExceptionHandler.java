package com.hiarc.hiarc.global.common.exception;

import java.lang.reflect.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;

/**
 * {@code void} 를 반환하는 {@code @Async} 메서드의 예외 기록. 호출자가 받을 곳이 없어 여기서 잡지 않으면 유실.
 * 인자의 {@code toString()} 에 이메일 같은 PII 가 있을 수 있어 파라미터 값은 찍지 않고 개수만 기록
 */
@Slf4j
public class GlobalAsyncExceptionHandler implements AsyncUncaughtExceptionHandler {

    @Override
    public void handleUncaughtException(Throwable ex, Method method, Object... params) {
        log.error(
                "비동기 메서드 예외 발생 - 메서드: {}.{}, 파라미터 수: {}, 메시지: {}",
                method.getDeclaringClass().getSimpleName(),
                method.getName(),
                params.length,
                ex.getMessage(),
                ex);
    }
}
