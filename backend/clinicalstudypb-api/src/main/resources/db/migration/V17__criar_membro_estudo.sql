
-- RF31: vínculos de usuários por estudo.
-- Estrutura e migração de dados conforme o MER v5.

CREATE TABLE membro_estudo (
    id            BIGSERIAL   PRIMARY KEY,
    usuario_id    BIGINT      NOT NULL REFERENCES usuario (id),
    estudo_id     BIGINT      NOT NULL REFERENCES estudo (id),
    papel         VARCHAR(20) NOT NULL,
    ativo         BOOLEAN     NOT NULL DEFAULT TRUE,
    criado_em     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT ck_membro_estudo_papel
        CHECK (papel IN ('PESQUISADOR', 'COORDENADOR')),

    CONSTRAINT uk_membro_estudo
        UNIQUE (usuario_id, estudo_id, papel)
);

CREATE INDEX ix_membro_estudo_estudo
    ON membro_estudo (estudo_id, papel);

-- Migração dos pesquisadores responsáveis pelos estudos existentes.
INSERT INTO membro_estudo (usuario_id, estudo_id, papel)
SELECT responsavel_id, id, 'PESQUISADOR'
FROM estudo;

-- Migração dos coordenadores existentes.
-- Preserva o acesso que os coordenadores possuíam na Release 2.
INSERT INTO membro_estudo (usuario_id, estudo_id, papel)
SELECT u.id, e.id, 'COORDENADOR'
FROM usuario u
CROSS JOIN estudo e
WHERE u.perfil = 'COORDENADOR';
