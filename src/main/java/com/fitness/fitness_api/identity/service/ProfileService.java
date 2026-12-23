package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.dto.ProfileDtos.*;
import com.fitness.fitness_api.identity.repository.ProfileRepository;
import com.fitness.fitness_api.identity.repository.ProfileRepository.ProfileRow;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class ProfileService {

    private final ProfileRepository repository;

    public ProfileService(ProfileRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public ProfileResponse get(UUID userId) {
        ProfileRow profile = requireActiveProfile(userId);
        BigDecimal bmi = profile.latestWeight() == null || profile.height() == null
            ? null
            : profile.latestWeight().divide(
                profile.height().divide(new BigDecimal("100"), 8, RoundingMode.HALF_UP).pow(2),
                2,
                RoundingMode.HALF_UP
            );

        return new ProfileResponse(
            profile.id(), profile.name(), profile.email(), profile.birthDate(), profile.height(),
            profile.activity(), profile.timeZone(), profile.latestWeight(), bmi
        );
    }

    @Transactional
    public ProfileResponse update(UUID userId, ProfileUpdateRequest request) {
        if (request.dateOfBirth() != null && request.dateOfBirth().isAfter(LocalDate.now())) {
            throw ApiException.badRequest("INVALID_BIRTH_DATE", "A data de nascimento não pode estar no futuro.");
        }
        try {
            ZoneId.of(request.timeZone());
        } catch (DateTimeException exception) {
            throw ApiException.badRequest("INVALID_TIME_ZONE", "Fuso horário inválido.");
        }

        if (!repository.update(userId, request)) {
            throw userNotFound();
        }
        return get(userId);
    }

    @Transactional
    public Measure addMeasure(UUID userId, MeasureRequest request) {
        if (request.measuredAt().isAfter(Instant.now().plusSeconds(60))) {
            throw ApiException.badRequest("INVALID_MEASURE_DATE", "A data da medição não pode estar no futuro.");
        }
        if (request.weightKg() == null && request.bodyFatPercent() == null
                && request.waistCm() == null && request.hipCm() == null
                && request.armCm() == null && request.thighCm() == null) {
            throw ApiException.badRequest("EMPTY_MEASURE", "Informe ao menos uma medida corporal.");
        }

        UUID id = repository.addMeasure(userId, request);
        if (id == null) {
            throw userNotFound();
        }
        return new Measure(
            id, request.measuredAt(), request.weightKg(), request.bodyFatPercent(),
            request.waistCm(), request.hipCm(), request.armCm(), request.thighCm(), request.notes()
        );
    }

    @Transactional(readOnly = true)
    public Page<Measure> measures(UUID userId, int page, int size) {
        validatePage(page, size);
        requireActiveProfile(userId);
        long total = repository.measureCount(userId);
        return new Page<>(repository.measures(userId, size, page * size),
            page, size, total, (int) Math.ceil((double) total / size));
    }

    @Transactional
    public Objective addObjective(UUID userId, ObjectiveRequest request) {
        if (request.endsOn() != null && request.endsOn().isBefore(request.startsOn())) {
            throw ApiException.badRequest(
                "INVALID_OBJECTIVE_PERIOD", "A data final não pode anteceder a inicial.");
        }
        UUID id = repository.addObjective(userId, request);
        if (id == null) {
            throw userNotFound();
        }
        return repository.objectives(userId).stream()
            .filter(objective -> objective.id().equals(id))
            .findFirst()
            .orElseThrow(() -> ApiException.notFound(
                "OBJECTIVE_NOT_FOUND", "Objetivo não encontrado."));
    }

    @Transactional(readOnly = true)
    public List<Objective> objectives(UUID userId) {
        requireActiveProfile(userId);
        return repository.objectives(userId);
    }

    @Transactional
    public void objectiveStatus(UUID userId, UUID objectiveId, ObjectiveStatusRequest request) {
        if (!repository.objectiveStatus(userId, objectiveId, request.status())) {
            throw ApiException.notFound("OBJECTIVE_NOT_FOUND", "Objetivo não encontrado.");
        }
    }

    @Transactional
    public Restriction addRestriction(UUID userId, RestrictionRequest request) {
        UUID id = repository.addRestriction(userId, request);
        if (id == null) {
            throw userNotFound();
        }
        return repository.restrictions(userId).stream()
            .filter(restriction -> restriction.id().equals(id))
            .findFirst()
            .orElseThrow(() -> ApiException.notFound(
                "RESTRICTION_NOT_FOUND", "Restrição não encontrada."));
    }

    @Transactional(readOnly = true)
    public List<Restriction> restrictions(UUID userId) {
        requireActiveProfile(userId);
        return repository.restrictions(userId);
    }

    @Transactional
    public void deleteRestriction(UUID userId, UUID restrictionId) {
        if (!repository.deleteRestriction(userId, restrictionId)) {
            throw ApiException.notFound("RESTRICTION_NOT_FOUND", "Restrição não encontrada.");
        }
    }

    @Transactional
    public Consent addConsent(UUID userId, ConsentRequest request) {
        UUID id = repository.recordConsent(userId, request);
        if (id == null) {
            throw userNotFound();
        }
        return repository.consents(userId).stream()
            .filter(consent -> consent.id().equals(id))
            .findFirst()
            .orElseThrow(() -> ApiException.notFound(
                "CONSENT_NOT_FOUND", "Consentimento não encontrado."));
    }

    @Transactional(readOnly = true)
    public List<Consent> consents(UUID userId) {
        requireActiveProfile(userId);
        return repository.consents(userId);
    }

    @Transactional
    public void revokeConsent(UUID userId, UUID consentId) {
        if (!repository.revokeConsent(userId, consentId)) {
            throw ApiException.notFound("CONSENT_NOT_FOUND", "Consentimento ativo não encontrado.");
        }
    }

    private ProfileRow requireActiveProfile(UUID userId) {
        ProfileRow profile = repository.profile(userId);
        if (profile == null) {
            throw userNotFound();
        }
        return profile;
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "Parâmetros de paginação inválidos.");
        }
    }

    private static ApiException userNotFound() {
        return ApiException.notFound("USER_NOT_FOUND", "Usuário não encontrado.");
    }

    public record Page<T>(List<T> content, int page, int size, long totalElements, int totalPages) {
    }
}
