package com.fitness.fitness_api.training;

import com.fitness.fitness_api.training.dto.TrainingDtos.PrescriptionInput;
import com.fitness.fitness_api.training.dto.TrainingDtos.SessionSetInput;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TrainingDtoValidationTest {

    private static Validator validator;
    private static jakarta.validation.ValidatorFactory factory;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void prescriptionRejectsNegativeLoadAndDistanceAndRpeAboveTen() {
        PrescriptionInput invalid = new PrescriptionInput(
            1, 8, 10, new BigDecimal("-0.01"), 90, 3600,
            new BigDecimal("-0.01"), new BigDecimal("10.1"), null
        );

        var violations = validator.validate(invalid);

        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("targetLoadKg")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("distanceMeters")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("targetRpe")));
    }

    @Test
    void executedSetRejectsNegativeLoadDistanceAndOutOfRangeRpeRir() {
        SessionSetInput invalid = new SessionSetInput(
            UUID.randomUUID(), 1, "NORMAL", 10, new BigDecimal("-1"), 90,
            86401, new BigDecimal("-1"), new BigDecimal("10.1"),
            new BigDecimal("-0.1"), null, null
        );

        var violations = validator.validate(invalid);

        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("loadKg")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("distanceMeters")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("durationSeconds")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("rpe")));
        assertTrue(violations.stream().anyMatch(v -> v.getPropertyPath().toString().equals("rir")));
    }

    @Test
    void validDistanceAndDurationInputsAreAccepted() {
        PrescriptionInput valid = new PrescriptionInput(
            1, 8, 10, new BigDecimal("42.50"), 90, 3600,
            new BigDecimal("1500.00"), new BigDecimal("8.5"), "Treadmill interval"
        );

        assertTrue(validator.validate(valid).isEmpty());
    }
}
