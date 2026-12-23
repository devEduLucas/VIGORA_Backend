package com.fitness.fitness_api.identity.repository;

import com.fitness.fitness_api.identity.domain.Permissao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PermissaoRepository extends JpaRepository<Permissao, UUID> {

    Optional<Permissao> findByCodigo(String codigo);
}
