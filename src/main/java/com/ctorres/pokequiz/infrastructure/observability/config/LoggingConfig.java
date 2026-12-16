package com.ctorres.pokequiz.infrastructure.observability.config;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.infrastructure.observability.logging.Slf4jLogManager;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InjectionPoint;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Scope;

@Configuration(proxyBeanMethods = false)
public class LoggingConfig {

    @Bean
    @Scope("prototype")
    public LogManager logManager(InjectionPoint injectionPoint) {

        Class<?> clazz = injectionPoint.getMember()
                .getDeclaringClass();

        return new Slf4jLogManager(
                LoggerFactory.getLogger(clazz)
        );
    }
}