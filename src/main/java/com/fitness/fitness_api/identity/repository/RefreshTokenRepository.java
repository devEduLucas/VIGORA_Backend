package com.fitness.fitness_api.identity.repository;

import com.fitness.fitness_api.identity.domain.RefreshToken;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select distinct token
        from RefreshToken token
        join fetch token.usuario usuario
        left join fetch usuario.papeis papel
        left join fetch papel.permissoes
        where token.hashToken = :hash
        """)
    Optional<RefreshToken> findByHashTokenForUpdate(@Param("hash") String hash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select token from RefreshToken token where token.familiaId = :familyId")
    List<RefreshToken> findByFamiliaIdForUpdate(@Param("familyId") UUID familyId);
}
