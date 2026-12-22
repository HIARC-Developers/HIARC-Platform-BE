package com.hiarc.hiarc.global.common.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.stereotype.Component;

/** 무상태 순수 도메인 로직(정책·파생 계산) 클래스에 부여. 리포지토리·애플리케이션 서비스 의존 금지 */
@Target({ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Component
public @interface DomainService {}
