package com.ctorres.pokequiz.application.port.in.user.register;

public interface RegisterUseCase {
    RegisterResult register(RegisterCommand command);
}