package com.ctorres.pokequiz.infrastructure.observability.logging;

import com.ctorres.pokequiz.application.port.out.LogManager;
import com.ctorres.pokequiz.application.port.out.LogManagerFactory;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class Slf4jLogManagerFactory implements LogManagerFactory {

    @Override
    public LogManager getLogger(Class<?> clazz) {
        return new Slf4jLogManager(LoggerFactory.getLogger(clazz));
    }
}