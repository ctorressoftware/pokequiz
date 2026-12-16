package com.ctorres.pokequiz.infrastructure.observability.logging;

import com.ctorres.pokequiz.application.port.out.LogManager;
import org.slf4j.Logger;

public final class Slf4jLogManager implements LogManager {

    private final Logger logger;

    public Slf4jLogManager(Logger logger) {
        this.logger = logger;
    }

    @Override
    public void trace(String message, Object... args) {
        logger.trace(message, args);
    }

    @Override
    public void debug(String message, Object... args) {
        logger.debug(message, args);
    }

    @Override
    public void info(String message, Object... args) {
        logger.info(message, args);
    }

    @Override
    public void warn(String message, Object... args) {
        logger.warn(message, args);
    }

    @Override
    public void error(String message, Object... args) {
        logger.error(message, args);
    }
}