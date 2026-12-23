package com.fitness.fitness_api.identity.exception;

public final class IdentityExceptions {

    private IdentityExceptions() {
    }

    public static class EmailAlreadyRegisteredException extends RuntimeException {
    }

    public static class InvalidCredentialsException extends RuntimeException {
    }

    public static class InvalidRefreshTokenException extends RuntimeException {
    }

    public static class InvalidPasswordException extends RuntimeException {
    }

    public static class UserNotFoundException extends RuntimeException {
    }
}
