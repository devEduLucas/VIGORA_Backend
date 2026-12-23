package com.fitness.fitness_api.identity.repository;

import com.fitness.fitness_api.identity.domain.Usuario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface UsuarioRepository extends JpaRepository<Usuario, UUID> {

    boolean existsByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {"papeis", "papeis.permissoes"})
    Optional<Usuario> findByEmailIgnoreCase(String email);

    @Query("""
        select distinct usuario
        from Usuario usuario
        left join fetch usuario.papeis papel
        left join fetch papel.permissoes
        where usuario.id = :id
        """)
    Optional<Usuario> buscarPorIdComPermissoes(@Param("id") UUID id);
}
