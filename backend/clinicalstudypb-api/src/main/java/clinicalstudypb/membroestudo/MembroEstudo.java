package clinicalstudypb.membroestudo;

import java.time.LocalDateTime;

import clinicalstudypb.estudo.Estudo;
import clinicalstudypb.usuario.Usuario;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

// RF31: vínculo de um usuário com um estudo específico.
@Entity
@Table(
    name = "membro_estudo",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_membro_estudo",
            columnNames = {
                "usuario_id",
                "estudo_id",
                "papel"
            }
        )
    },
    indexes = {
        @Index(
            name = "ix_membro_estudo_estudo",
            columnList = "estudo_id, papel"
        )
    }
)
public class MembroEstudo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "usuario_id",
        nullable = false,
        updatable = false
    )
    private Usuario usuario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "estudo_id",
        nullable = false,
        updatable = false
    )
    private Estudo estudo;

    @Enumerated(EnumType.STRING)
    @Column(
        nullable = false,
        length = 20,
        updatable = false
    )
    private PapelMembroEstudo papel;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(
        name = "criado_em",
        nullable = false,
        updatable = false
    )
    private LocalDateTime criadoEm;

    @Column(
        name = "atualizado_em",
        nullable = false
    )
    private LocalDateTime atualizadoEm;

    protected MembroEstudo() {
        // Exigido pelo JPA.
    }

    public MembroEstudo(
            Usuario usuario,
            Estudo estudo,
            PapelMembroEstudo papel) {

        this.usuario = usuario;
        this.estudo = estudo;
        this.papel = papel;
        this.ativo = true;
    }

    @PrePersist
    void aoCriar() {
        criadoEm = LocalDateTime.now();
        atualizadoEm = criadoEm;
    }

    @PreUpdate
    void aoAtualizar() {
        atualizadoEm = LocalDateTime.now();
    }

    // Desativa o vínculo sem excluir seu histórico.
    public void desativar() {
        this.ativo = false;
    }

    // Reativa um vínculo existente.
    public void reativar() {
        this.ativo = true;
    }

    public Long getId() {
        return id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public Estudo getEstudo() {
        return estudo;
    }

    public PapelMembroEstudo getPapel() {
        return papel;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }

}