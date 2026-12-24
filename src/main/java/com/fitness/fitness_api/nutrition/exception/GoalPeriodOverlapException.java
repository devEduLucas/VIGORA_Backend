package com.fitness.fitness_api.nutrition.exception;

public class GoalPeriodOverlapException extends RuntimeException {
    public GoalPeriodOverlapException(String message) {
        super(message);
    }
}
