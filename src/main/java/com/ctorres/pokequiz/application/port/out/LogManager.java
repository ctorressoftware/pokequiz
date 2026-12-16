package com.ctorres.pokequiz.application.port.out;

public interface LogManager {

    void trace(String message, Object... args);

    void info(String message, Object... args);

    void debug(String message, Object... args);

    void warn(String message, Object... args);

    void error(String message, Object... args);
}
