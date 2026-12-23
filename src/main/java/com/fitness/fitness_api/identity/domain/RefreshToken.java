package com.fitness.fitness_api.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
@Getter
@Setter
@NoArgsConstructor
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "hash_token", nullable = false, unique = true, length = 64, columnDefinition = "CHAR(64)")
    private String hashToken;

    @JdbcTypeCode(SqlTypes.BINARY)
    @Column(name = "familia_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID familiaId;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    @Column(name = "expira_em", nullable = false)
    private LocalDateTime expiraEm;

    @Column(name = "revogado_em")
    private LocalDateTime revogadoEm;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "substituido_por_id")
    private RefreshToken substituidoPor;

    public RefreshToken(Usuario usuario, String hashToken, UUID familiaId,
                        LocalDateTime criadoEm, LocalDateTime expiraEm) {
        this.usuario = usuario;
        this.hashToken = hashToken;
        this.familiaId = familiaId;
        this.criadoEm = criadoEm;
        this.expiraEm = expiraEm;
    }
}
