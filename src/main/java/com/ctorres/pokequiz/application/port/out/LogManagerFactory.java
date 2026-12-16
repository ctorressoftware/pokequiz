package com.ctorres.pokequiz.application.port.out;

public interface LogManagerFactory {
    LogManager getLogger(Class<?> clazz);
}
