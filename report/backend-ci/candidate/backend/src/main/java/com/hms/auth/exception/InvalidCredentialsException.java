package com.hms.modules.auth.exception;

import com.hms.common.exception.UnauthorizedException;
/** Allows only a bad-password attempt counter to commit while login is rejected. */
public class InvalidCredentialsException extends UnauthorizedException {
    public InvalidCredentialsException() { super("AUTH_INVALID_CREDENTIALS", "Invalid email or password"); }
}
