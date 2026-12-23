package com.fitness.fitness_api.identity.repository;

import com.fitness.fitness_api.identity.domain.Papel;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PapelRepository extends JpaRepository<Papel, UUID> {

    @EntityGraph(attributePaths = "permissoes")
    Optional<Papel> findByCodigo(String codigo);
}
