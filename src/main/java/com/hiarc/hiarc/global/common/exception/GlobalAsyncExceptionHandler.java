package com.hiarc.hiarc.global.common.exception;

import java.lang.reflect.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;

/**
 * {@code void} 를 반환하는 {@code @Async} 메서드에서 빠져나온 예외를 기록한다. 호출자가 받아볼 곳이 없어 여기서 잡지 않으면 조용히 사라진다.
 *
 * <p><b>파라미터 값을 찍지 않는다.</b> 비동기 메서드의 인자는 엔티티·DTO 인 경우가 많고 그 {@code toString()} 안에는 이메일
 * 주소 같은 PII 가 그대로 들어 있다. 한 번 CloudWatch 에 평문으로 남으면 회수할 수 없으므로 어느 클래스의 어느 메서드였는지와 인자
 * 개수만 남긴다 — 원인 추적에는 스택트레이스가 훨씬 쓸모 있다.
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
