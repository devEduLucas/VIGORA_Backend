package com.fitness.fitness_api.nutrition.exception;

public class GoalOwnerNotFoundException extends RuntimeException {
    public GoalOwnerNotFoundException(String message) {
        super(message);
    }
}
