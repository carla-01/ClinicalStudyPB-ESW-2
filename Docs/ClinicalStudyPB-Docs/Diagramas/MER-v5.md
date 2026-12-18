---
tags:
  - clinicalstudypb
  - eng-sw-2
  - mer
  - manutencao
atualizado: 2026-12-17
status: Em revisão (PR até 17/12)
depende: T-163
continua: "MER-v3.md"
---

# ClinicalStudyPB: MER/DER da manutenção (RF23 a RF31)

> [!NOTE]
> Continua o modelo que está na develop: o [MER-v3](MER-v3.md) (RF12 a RF20) e as migrações V1 a V16. O pedido era partir do MER-v4, mas nenhuma branch tem esse arquivo. Por isso a base deste documento é o MER-v3 junto com as migrações. Se o T-163 publicar um MER-v4 com outras mudanças, elas entram aqui antes do merge.
>
> Este documento **só acrescenta**. Nenhuma tabela, coluna, CHECK ou índice que já existe é removido ou renomeado, e as migrações V1 a V16 não mudam. Mude este documento antes de criar uma migração diferente.

> [!WARNING]
> **Premissas a confirmar com o plano de manutenção (T-163)**
> 1. **Pedidos.** A task fala em `solicitacao_reagendamento` e `solicitacao_retirada`. No banco existe uma tabela só, `solicitacao`, com `tipo` (MER-v3, decisão 11). Para não perder nada, os dois status novos entram nessa tabela, cada um permitido só para o seu `tipo` (decisão 5).
> 2. **ENCERRADA** é o fim de um reagendamento PENDENTE que perdeu o objeto: a visita saiu de AGENDADA ou o participante foi retirado. É o sistema que encerra, sem decisão do coordenador.
> 3. **EFETIVADA** quer dizer que a retirada já foi aplicada ao participante. APROVADA passa a ser o estado intermediário: aprovada, mas ainda sem efeito.
> 4. **Retiradas na migração.** As retiradas APROVADA que já foram aplicadas (participante RETIRADO) viram EFETIVADA. Uma retirada **PENDENTE** continua PENDENTE: a migração não decide no lugar do coordenador.

---

## 1. Decisões

| # | Tema | Decisão | Item da task |
|---|---|---|---|
| 1 | Equipe do estudo | Tabela nova `membro_estudo` (usuário, estudo, papel, ativo), única por `(usuario_id, estudo_id, papel)`. Hoje qualquer COORDENADOR age em qualquer estudo (`SecurityConfig` só olha o perfil). Com a tabela, o acesso passa a depender do vínculo | 2 |
| 2 | `estudo.responsavel_id` | **Continua** na tabela, porque é o responsável oficial (RF04). O responsável também ganha um vínculo PESQUISADOR em `membro_estudo`, e trocar o responsável cria ou reativa esse vínculo (regra da service) | 2 |
| 3 | Papel × perfil | `papel` aceita PESQUISADOR ou COORDENADOR e precisa ser igual ao `usuario.perfil`. Como o CHECK não enxerga outra tabela, a service valida. A conta desativada (`usuario.ativo`) continua bloqueando o login, com ou sem vínculo | 2 |
| 4 | Duração | `duracao_minutos > 0` na `visita_prevista` (padrão do protocolo, 60) e na `visita` (copiada da visita prevista no agendamento e ajustável depois). Sem default na `visita`, para a service sempre informar | 3 |
| 5 | Status novos dos pedidos | `solicitacao.status` ganha ENCERRADA (só REAGENDAMENTO) e EFETIVADA (só RETIRADA), com a coluna `efetivada_em`. ENCERRADA é feita pelo sistema: não tem `decidida_por_id`, e o motivo vai em `justificativa` | 4 |
| 6 | Histórico de horário | Tabela `historico_horario_visita` com uma linha a cada mudança de `data_hora` ou `duracao_minutos` de uma visita (reagendamento do coordenador ou pedido aprovado). Guarda os valores antes e depois, o pedido de origem (se houver), quem mudou e quando | 3 |
| 7 | Versão da atividade | `atividade_versao` guarda como a atividade é medida: tipo, unidade, obrigatória, mínimo, máximo e desde quando vale. A descrição continua em `atividade`. Mudar a medição cria uma versão nova e não altera a anterior | 5 |
| 8 | Resultado × versão | `resultado_atividade.atividade_versao_id` registra a versão que valia quando o resultado foi registrado. Uma FK composta garante que a versão é da mesma atividade. `valor_numerico` é obrigatório quando a versão é NUMERICO e precisa ficar entre o mínimo e o máximo (validado na service). `resultado` (texto) continua obrigatório | 5 |
| 9 | Correção de resultado | `resultado_correcao` guarda o valor anterior, o valor novo, a justificativa (obrigatória), o autor e a data. Depois da V21, regravar um resultado que já existe conta como correção e exige justificativa. O upsert sem rastro do RF14 acaba | 5 |
| 10 | Editar visita prevista | Hoje a edição apaga e recria as atividades (`VisitaPrevista.atividades.clear()`). Com versões, a edição precisa manter o `id` da atividade e criar uma versão nova. A mudança fica na task de RF que usar `atividade_versao` | 5 |
| 11 | Lista de espera | `lista_espera` (candidato, estudo, entrou_em, status, saiu_em). A fila é por `entrou_em` e depois `id`. Cada candidato tem no máximo uma entrada AGUARDANDO (índice único parcial). Uma FK composta garante que o `estudo_id` é o mesmo do candidato | 6 |
| 12 | Padrão das migrações | Uma migração por assunto, com a estrutura e o preenchimento dos dados antigos no mesmo arquivo, como a V13 fez. No PostgreSQL, o Flyway roda cada arquivo numa transação: se o preenchimento falhar, a estrutura também volta | 7, 8 |

---

## 2. Diagrama

Só as tabelas novas ou alteradas. As demais estão no [MER-v3](MER-v3.md) e no [MER-v2](MER-v2.md).

```mermaid
erDiagram
    USUARIO ||--o{ MEMBRO_ESTUDO : "participa da equipe"
    ESTUDO ||--o{ MEMBRO_ESTUDO : "tem na equipe"
    USUARIO ||--o{ ESTUDO : "é responsável (responsavel_id)"
    ESTUDO ||--o{ VISITA_PREVISTA : "prevê"
    VISITA_PREVISTA ||--o{ ATIVIDADE : "contém"
    ATIVIDADE ||--|{ ATIVIDADE_VERSAO : "é medida conforme"
    USUARIO ||--o{ ATIVIDADE_VERSAO : "cria (autor)"
    CANDIDATO ||--o{ VISITA : "tem"
    VISITA_PREVISTA ||--o{ VISITA : "é agendada como"
    VISITA ||--o{ HISTORICO_HORARIO_VISITA : "muda de horário"
    SOLICITACAO |o--o{ HISTORICO_HORARIO_VISITA : "origina (reagendamento aprovado)"
    USUARIO ||--o{ HISTORICO_HORARIO_VISITA : "altera"
    CANDIDATO ||--o{ SOLICITACAO : "pede pelo app"
    VISITA |o--o{ SOLICITACAO : "reagendamento de"
    VISITA ||--o{ RESULTADO_ATIVIDADE : "registra"
    ATIVIDADE ||--o{ RESULTADO_ATIVIDADE : "é medida em"
    ATIVIDADE_VERSAO ||--o{ RESULTADO_ATIVIDADE : "valia no registro"
    RESULTADO_ATIVIDADE ||--o{ RESULTADO_CORRECAO : "é corrigido"
    USUARIO ||--o{ RESULTADO_CORRECAO : "corrige"
    CANDIDATO ||--o{ LISTA_ESPERA : "aguarda vaga"
    ESTUDO ||--o{ LISTA_ESPERA : "tem fila"

    MEMBRO_ESTUDO {
        bigint id PK
        bigint usuario_id FK
        bigint estudo_id FK
        varchar papel "PESQUISADOR, COORDENADOR"
        boolean ativo
    }
    VISITA_PREVISTA {
        bigint id PK
        bigint estudo_id FK
        int ordem
        varchar nome
        int dia_previsto
        int janela_dias
        int duracao_minutos "NOVO, > 0, padrão 60"
    }
    VISITA {
        bigint id PK
        bigint candidato_id FK
        bigint visita_prevista_id FK
        timestamp data_hora
        int duracao_minutos "NOVO, > 0"
        varchar status "AGENDADA, REALIZADA, AUSENTE, CANCELADA"
        timestamp presenca_confirmada_em
    }
    HISTORICO_HORARIO_VISITA {
        bigint id PK
        bigint visita_id FK
        timestamp data_hora_anterior
        int duracao_minutos_anterior
        timestamp data_hora_nova
        int duracao_minutos_nova
        bigint solicitacao_id FK "opcional"
        bigint alterado_por_id FK
        timestamp alterado_em
    }
    SOLICITACAO {
        bigint id PK
        bigint candidato_id FK
        varchar tipo "REAGENDAMENTO, RETIRADA"
        varchar status "PENDENTE, APROVADA, RECUSADA, ENCERRADA (reag.), EFETIVADA (ret.)"
        bigint visita_id FK
        date data_sugerida
        bigint decidida_por_id FK "vazio na ENCERRADA"
        timestamp decidida_em
        varchar justificativa "recusa ou motivo do encerramento"
        timestamp efetivada_em "NOVO, só EFETIVADA"
    }
    ATIVIDADE {
        bigint id PK
        bigint visita_prevista_id FK
        int ordem
        varchar descricao
    }
    ATIVIDADE_VERSAO {
        bigint id PK
        bigint atividade_id FK
        int versao "1, 2, ..."
        varchar tipo "TEXTO, NUMERICO"
        varchar unidade "só NUMERICO"
        boolean obrigatoria
        numeric minimo "só NUMERICO"
        numeric maximo "só NUMERICO"
        timestamp vigente_desde
        bigint autor_id FK
    }
    RESULTADO_ATIVIDADE {
        bigint id PK
        bigint visita_id FK
        bigint atividade_id FK
        bigint atividade_versao_id FK "NOVO"
        varchar resultado
        numeric valor_numerico "NOVO, só NUMERICO"
        varchar observacao
        bigint registrado_por_id FK
        timestamp registrado_em
    }
    RESULTADO_CORRECAO {
        bigint id PK
        bigint resultado_atividade_id FK
        varchar valor_anterior
        varchar valor_novo
        varchar justificativa
        bigint corrigido_por_id FK
        timestamp corrigido_em
    }
    LISTA_ESPERA {
        bigint id PK
        bigint candidato_id FK
        bigint estudo_id FK
        timestamp entrou_em
        varchar status "AGUARDANDO, INCLUIDO, REMOVIDO"
        timestamp saiu_em "vazio enquanto AGUARDANDO"
    }
```

As tabelas novas também têm `criado_em`, e as que podem ser alteradas (`membro_estudo` e `lista_espera`) têm `atualizado_em`. O histórico, as versões e as correções só recebem inserções e não têm `atualizado_em`.

---

## 3. Dicionário de dados

### 3.1 `membro_estudo`: V17

| Coluna | Tipo | Nulo | Regra |
|---|---|---|---|
| `usuario_id` | BIGINT FK `usuario` | não | O perfil do usuário é igual a `papel` (service) |
| `estudo_id` | BIGINT FK `estudo` | não | |
| `papel` | VARCHAR(20) | não | CHECK: PESQUISADOR ou COORDENADOR |
| `ativo` | BOOLEAN | não | Padrão TRUE. Desativar o vínculo tira o acesso ao estudo sem apagar o que a pessoa já registrou |

Único: `uk_membro_estudo (usuario_id, estudo_id, papel)`. Índice: `ix_membro_estudo_estudo (estudo_id, papel)`, para listar a equipe de um estudo.

### 3.2 `visita_prevista.duracao_minutos` e `visita.duracao_minutos`: V18

| Tabela.coluna | Tipo | Nulo | Regra |
|---|---|---|---|
| `visita_prevista.duracao_minutos` | INTEGER | não | CHECK `> 0`; DEFAULT 60 |
| `visita.duracao_minutos` | INTEGER | não | CHECK `> 0`. O DEFAULT 60 só existe durante a V18, para preencher as visitas antigas, e depois é removido |

### 3.3 `historico_horario_visita`: V18

| Coluna | Tipo | Nulo | Regra |
|---|---|---|---|
| `visita_id` | BIGINT FK `visita` | não | |
| `data_hora_anterior` / `duracao_minutos_anterior` | TIMESTAMP / INTEGER | não | Valores antes da mudança |
| `data_hora_nova` / `duracao_minutos_nova` | TIMESTAMP / INTEGER | não | Valores depois da mudança. CHECK: pelo menos um dos dois mudou |
| `solicitacao_id` | BIGINT FK `solicitacao` | sim | Preenchida quando a mudança veio de um pedido aprovado (RF19) |
| `alterado_por_id` | BIGINT FK `usuario` | não | |
| `alterado_em` | TIMESTAMP | não | DEFAULT CURRENT_TIMESTAMP |

CHECK: as durações são `> 0`. Índice: `(visita_id, alterado_em)`.

### 3.4 `solicitacao`: V19

| Mudança | Regra |
|---|---|
| `efetivada_em` TIMESTAMP, nulo | Preenchida se e somente se o status é EFETIVADA |
| `ck_solicitacao_status` (recriado) | PENDENTE, APROVADA e RECUSADA valem para os dois tipos; ENCERRADA só para REAGENDAMENTO; EFETIVADA só para RETIRADA |
| `ck_solicitacao_decisao` (recriado) | PENDENTE: sem decisão. ENCERRADA: `decidida_em` obrigatória e `decidida_por_id` vazio. APROVADA, RECUSADA e EFETIVADA: `decidida_em` e `decidida_por_id` obrigatórios |
| `ck_solicitacao_justificativa` (recriado) | Obrigatória na RECUSADA e na ENCERRADA |

Os índices únicos parciais de PENDENTE (MER-v3, decisão 13) não mudam.

### 3.5 `atividade_versao`: V20

| Coluna | Tipo | Nulo | Regra |
|---|---|---|---|
| `atividade_id` | BIGINT FK `atividade` ON DELETE CASCADE | não | A atividade que tem resultado já não pode ser apagada (FK do `resultado_atividade`) |
| `versao` | INTEGER | não | CHECK `> 0`; único com `atividade_id` |
| `tipo` | VARCHAR(20) | não | CHECK: TEXTO ou NUMERICO |
| `unidade` | VARCHAR(30) | sim | Só no NUMERICO (CHECK) |
| `obrigatoria` | BOOLEAN | não | DEFAULT FALSE. Se for TRUE, a visita REALIZADA precisa do resultado dessa atividade |
| `minimo` / `maximo` | NUMERIC(12,3) | sim | Só no NUMERICO; `minimo <= maximo` (CHECK) |
| `vigente_desde` | TIMESTAMP | não | A versão que vale para um resultado é a maior que tem `vigente_desde <= registrado_em` |
| `autor_id` | BIGINT FK `usuario` | não | Pesquisador que criou a versão |

Únicos: `uk_atividade_versao (atividade_id, versao)` e `uk_atividade_versao_id_atividade (id, atividade_id)`. O segundo é o alvo da FK composta do resultado.

### 3.6 `resultado_atividade`: V20

| Coluna nova | Tipo | Nulo | Regra |
|---|---|---|---|
| `atividade_versao_id` | BIGINT | não (depois do preenchimento) | FK composta `(atividade_versao_id, atividade_id)` → `atividade_versao (id, atividade_id)` |
| `valor_numerico` | NUMERIC(12,3) | sim | Obrigatório e dentro da faixa quando a versão é NUMERICO (service) |

O que já existia continua igual: `resultado` NOT NULL, único `(visita_id, atividade_id)`, FK de `atividade_id` sem cascade.

### 3.7 `resultado_correcao`: V21

| Coluna | Tipo | Nulo | Regra |
|---|---|---|---|
| `resultado_atividade_id` | BIGINT FK `resultado_atividade` | não | |
| `valor_anterior` / `valor_novo` | VARCHAR(500) | não | O texto de `resultado` antes e depois. No NUMERICO, o número formatado. CHECK: são diferentes |
| `justificativa` | VARCHAR(500) | não | |
| `corrigido_por_id` | BIGINT FK `usuario` | não | |
| `corrigido_em` | TIMESTAMP | não | DEFAULT CURRENT_TIMESTAMP |

Índice: `(resultado_atividade_id, corrigido_em)`. A correção também atualiza a linha do `resultado_atividade` (`registrado_por_id`, `registrado_em`), na mesma transação.

### 3.8 `lista_espera`: V22

| Coluna | Tipo | Nulo | Regra |
|---|---|---|---|
| `candidato_id` / `estudo_id` | BIGINT | não | FK composta → `candidato (id, estudo_id)`, mais a FK de `estudo_id` → `estudo` |
| `entrou_em` | TIMESTAMP | não | DEFAULT CURRENT_TIMESTAMP |
| `status` | VARCHAR(20) | não | CHECK: AGUARDANDO, INCLUIDO ou REMOVIDO; padrão AGUARDANDO |
| `saiu_em` | TIMESTAMP | sim | CHECK: vazio se e somente se AGUARDANDO, e `saiu_em >= entrou_em` |

Índices: único parcial `(candidato_id) WHERE status = 'AGUARDANDO'`; `(estudo_id, status, entrou_em)` para ler a fila. A V22 cria o único `uk_candidato_id_estudo (id, estudo_id)` no `candidato`, que é o alvo da FK composta. Nenhuma coluna do candidato muda.

### Estados novos

```mermaid
stateDiagram-v2
    state "Pedido de reagendamento" as R {
        [*] --> PENDENTE
        PENDENTE --> APROVADA : coordenador aprova (horário vai para o histórico)
        PENDENTE --> RECUSADA : coordenador recusa
        PENDENTE --> ENCERRADA : visita saiu de AGENDADA (sistema)
    }
    state "Pedido de retirada" as T {
        [*] --> PENDENTE_R
        PENDENTE_R --> APROVADA_R : coordenador aprova
        PENDENTE_R --> RECUSADA_R : coordenador recusa
        APROVADA_R --> EFETIVADA : retirada aplicada ao participante
    }
    state "Lista de espera" as L {
        [*] --> AGUARDANDO
        AGUARDANDO --> INCLUIDO : vaga liberada e candidato incluído
        AGUARDANDO --> REMOVIDO : saiu da fila
    }
```

`PENDENTE_R`, `APROVADA_R` e `RECUSADA_R` são os mesmos valores PENDENTE, APROVADA e RECUSADA (o Mermaid não aceita repetir o nome de um estado).

---

## 4. Plano de migração

### 4.1 Numeração

A última migração da develop é a **V16** (`V16__seed_solicitacoes.sql`, commit `26b5256`). As próximas ficam reservadas assim. Se uma task precisar de outro número, ela atualiza esta tabela no mesmo PR. O `spring.flyway.out-of-order=true` aceita que as branches entrem fora de ordem, mas cada número só pode ser usado uma vez.

| Versão | Arquivo | Conteúdo | Depende de |
|---|---|---|---|
| V17 | `V17__criar_membro_estudo.sql` | `membro_estudo` + vínculos dos estudos existentes | V3 |
| V18 | `V18__adicionar_duracao_e_historico_horario.sql` | `duracao_minutos` (visita prevista e visita) + `historico_horario_visita` | V11, V15 |
| V19 | `V19__status_encerrada_efetivada_solicitacao.sql` | status novos e `efetivada_em` + ajuste dos pedidos existentes | V15 |
| V20 | `V20__criar_atividade_versao.sql` | `atividade_versao` + versão 1 + `resultado_atividade.atividade_versao_id` e `valor_numerico` | V6, V12 |
| V21 | `V21__criar_resultado_correcao.sql` | `resultado_correcao` | V20 |
| V22 | `V22__criar_lista_espera.sql` | `lista_espera` | V4 |
| V23 | `V23__seed_manutencao.sql` | (reservada) seed de demonstração de RF23 a RF31, se a equipe quiser | V17 a V22 |

> [!IMPORTANT]
> O backend usa `spring.jpa.hibernate.ddl-auto=validate`. Por isso cada migração precisa entrar **no mesmo PR** que a mudança nas entidades. Duas delas quebram o código atual se entrarem sozinhas:
> - **V18**: `visita.duracao_minutos` fica NOT NULL e sem default, então o `VisitaService` atual não consegue mais agendar.
> - **V19**: os pedidos existentes passam a ter status EFETIVADA e ENCERRADA, e o enum `StatusSolicitacao` só conhece PENDENTE, APROVADA e RECUSADA. Ler esses pedidos dá erro no Hibernate.
>
> A V20 também precisa do mapeamento novo junto, porque `atividade_versao_id` fica NOT NULL e o `ResultadoService` atual não preenche essa coluna.

### 4.2 V17: vínculos a partir do responsável e dos coordenadores

```sql
CREATE TABLE membro_estudo (
    id            BIGSERIAL   PRIMARY KEY,
    usuario_id    BIGINT      NOT NULL REFERENCES usuario (id),
    estudo_id     BIGINT      NOT NULL REFERENCES estudo (id),
    papel         VARCHAR(20) NOT NULL,
    ativo         BOOLEAN     NOT NULL DEFAULT TRUE,
    criado_em     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    atualizado_em TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_membro_estudo_papel CHECK (papel IN ('PESQUISADOR', 'COORDENADOR')),
    CONSTRAINT uk_membro_estudo UNIQUE (usuario_id, estudo_id, papel)
);
CREATE INDEX ix_membro_estudo_estudo ON membro_estudo (estudo_id, papel);

-- O responsável de cada estudo vira membro PESQUISADOR
INSERT INTO membro_estudo (usuario_id, estudo_id, papel)
SELECT responsavel_id, id, 'PESQUISADOR' FROM estudo;

-- Hoje todo COORDENADOR atua em todos os estudos: cada um ganha vínculo com todos, para ninguém perder acesso
INSERT INTO membro_estudo (usuario_id, estudo_id, papel)
SELECT u.id, e.id, 'COORDENADOR'
FROM usuario u CROSS JOIN estudo e
WHERE u.perfil = 'COORDENADOR';
```

Os coordenadores entram em todos os estudos porque esse é o acesso que eles têm hoje. Vincular só quem já registrou algo no estudo (agendou, decidiu um pedido etc.) tiraria o acesso de quem ainda não agiu em um estudo aberto. Depois da migração, o administrador ou o responsável desativa os vínculos que não fazem sentido. O vínculo de coordenador inativo é inofensivo, porque `usuario.ativo = FALSE` já impede o login.

### 4.3 V18: duração padrão de 60 minutos e histórico de horário

```sql
ALTER TABLE visita_prevista
    ADD COLUMN duracao_minutos INTEGER NOT NULL DEFAULT 60,
    ADD CONSTRAINT ck_visita_prevista_duracao CHECK (duracao_minutos > 0);

-- O DEFAULT preenche as visitas existentes com 60 e depois sai: a service passa a informar a duração
ALTER TABLE visita
    ADD COLUMN duracao_minutos INTEGER NOT NULL DEFAULT 60,
    ADD CONSTRAINT ck_visita_duracao CHECK (duracao_minutos > 0);
ALTER TABLE visita ALTER COLUMN duracao_minutos DROP DEFAULT;

CREATE TABLE historico_horario_visita (
    id                       BIGSERIAL PRIMARY KEY,
    visita_id                BIGINT    NOT NULL REFERENCES visita (id),
    data_hora_anterior       TIMESTAMP NOT NULL,
    duracao_minutos_anterior INTEGER   NOT NULL,
    data_hora_nova           TIMESTAMP NOT NULL,
    duracao_minutos_nova     INTEGER   NOT NULL,
    solicitacao_id           BIGINT    REFERENCES solicitacao (id),
    alterado_por_id          BIGINT    NOT NULL REFERENCES usuario (id),
    alterado_em              TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    criado_em                TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT ck_historico_horario_duracoes CHECK (duracao_minutos_anterior > 0 AND duracao_minutos_nova > 0),
    CONSTRAINT ck_historico_horario_mudou CHECK (
        data_hora_anterior <> data_hora_nova OR duracao_minutos_anterior <> duracao_minutos_nova)
);
CREATE INDEX ix_historico_horario_visita ON historico_horario_visita (visita_id, alterado_em);
```

O histórico **não** é preenchido com dados antigos. Até agora o reagendamento sobrescrevia `visita.data_hora` sem guardar o valor anterior, então não há de onde tirar esses dados. O histórico começa a ser gravado a partir da V18.

### 4.4 V19: ENCERRADA, EFETIVADA e ajuste dos pedidos existentes

```sql
ALTER TABLE solicitacao ADD COLUMN efetivada_em TIMESTAMP;

ALTER TABLE solicitacao
    DROP CONSTRAINT ck_solicitacao_status,
    DROP CONSTRAINT ck_solicitacao_decisao,
    DROP CONSTRAINT ck_solicitacao_justificativa;

-- Retiradas já aplicadas: APROVADA com participante RETIRADO vira EFETIVADA, com a data da retirada
UPDATE solicitacao s
   SET status = 'EFETIVADA',
       efetivada_em = COALESCE(c.retirada_registrada_em, s.decidida_em)
  FROM candidato c
 WHERE c.id = s.candidato_id
   AND s.tipo = 'RETIRADA' AND s.status = 'APROVADA' AND c.status = 'RETIRADO';

-- Reagendamentos pendentes de visitas que já não estão AGENDADAS: encerrados pelo sistema
UPDATE solicitacao s
   SET status = 'ENCERRADA',
       decidida_em = CURRENT_TIMESTAMP,
       justificativa = 'Encerrado na migração V19: a visita não está mais agendada'
  FROM visita v
 WHERE v.id = s.visita_id
   AND s.tipo = 'REAGENDAMENTO' AND s.status = 'PENDENTE' AND v.status <> 'AGENDADA';

ALTER TABLE solicitacao
    ADD CONSTRAINT ck_solicitacao_status CHECK (
        status IN ('PENDENTE', 'APROVADA', 'RECUSADA')
        OR (tipo = 'REAGENDAMENTO' AND status = 'ENCERRADA')
        OR (tipo = 'RETIRADA' AND status = 'EFETIVADA')),
    ADD CONSTRAINT ck_solicitacao_decisao CHECK (
        (status = 'PENDENTE' AND decidida_em IS NULL AND decidida_por_id IS NULL)
        OR (status = 'ENCERRADA' AND decidida_em IS NOT NULL AND decidida_por_id IS NULL)
        OR (status IN ('APROVADA', 'RECUSADA', 'EFETIVADA') AND decidida_em IS NOT NULL AND decidida_por_id IS NOT NULL)),
    ADD CONSTRAINT ck_solicitacao_justificativa CHECK (
        status NOT IN ('RECUSADA', 'ENCERRADA') OR justificativa IS NOT NULL),
    ADD CONSTRAINT ck_solicitacao_efetivacao CHECK ((status = 'EFETIVADA') = (efetivada_em IS NOT NULL));
```

As retiradas PENDENTE (no seed, a do Lucas na V16) **continuam PENDENTE**. Elas só viram EFETIVADA quando o coordenador aprovar e a retirada for aplicada.

### 4.5 V20: versão 1 de cada atividade e resultados apontando para ela

```sql
CREATE TABLE atividade_versao (
    id            BIGSERIAL     PRIMARY KEY,
    atividade_id  BIGINT        NOT NULL REFERENCES atividade (id) ON DELETE CASCADE,
    versao        INTEGER       NOT NULL,
    tipo          VARCHAR(20)   NOT NULL,
    unidade       VARCHAR(30),
    obrigatoria   BOOLEAN       NOT NULL DEFAULT FALSE,
    minimo        NUMERIC(12,3),
    maximo        NUMERIC(12,3),
    vigente_desde TIMESTAMP     NOT NULL,
    autor_id      BIGINT        NOT NULL REFERENCES usuario (id),
    criado_em     TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_atividade_versao UNIQUE (atividade_id, versao),
    CONSTRAINT uk_atividade_versao_id_atividade UNIQUE (id, atividade_id),
    CONSTRAINT ck_atividade_versao_numero CHECK (versao > 0),
    CONSTRAINT ck_atividade_versao_tipo CHECK (tipo IN ('TEXTO', 'NUMERICO')),
    CONSTRAINT ck_atividade_versao_numerica CHECK (
        tipo = 'NUMERICO' OR (unidade IS NULL AND minimo IS NULL AND maximo IS NULL)),
    CONSTRAINT ck_atividade_versao_faixa CHECK (minimo IS NULL OR maximo IS NULL OR minimo <= maximo)
);

-- Versão 1 de cada atividade existente: TEXTO (o resultado de hoje é texto livre), não obrigatória (para não
-- invalidar visitas já realizadas), criada pelo responsável do estudo e vigente desde o início do estudo
INSERT INTO atividade_versao (atividade_id, versao, tipo, obrigatoria, vigente_desde, autor_id)
SELECT a.id, 1, 'TEXTO', FALSE, LEAST(e.criado_em, e.data_inicio::timestamp), e.responsavel_id
FROM atividade a
JOIN visita_prevista vp ON vp.id = a.visita_prevista_id
JOIN estudo e ON e.id = vp.estudo_id;

ALTER TABLE resultado_atividade
    ADD COLUMN atividade_versao_id BIGINT,
    ADD COLUMN valor_numerico      NUMERIC(12,3);

UPDATE resultado_atividade r
   SET atividade_versao_id = av.id
  FROM atividade_versao av
 WHERE av.atividade_id = r.atividade_id AND av.versao = 1;

ALTER TABLE resultado_atividade
    ALTER COLUMN atividade_versao_id SET NOT NULL,
    ADD CONSTRAINT fk_resultado_atividade_versao FOREIGN KEY (atividade_versao_id, atividade_id)
        REFERENCES atividade_versao (id, atividade_id);
CREATE INDEX ix_resultado_atividade_versao ON resultado_atividade (atividade_versao_id);
```

A `atividade` não tem `criado_em`, então a data da versão 1 vem do estudo. O `LEAST` com `data_inicio` cobre os seeds que registram resultados com datas anteriores à criação do estudo no banco.

### 4.6 V21 e V22: tabelas novas, sem dados antigos

`resultado_correcao` e `lista_espera` são criadas como descrito nas seções 3.7 e 3.8. Elas ficam vazias: até agora nenhuma correção foi rastreada e não existia fila. Os candidatos ELEGIVEL de estudos lotados **não** entram na fila automaticamente, porque a ordem de chegada deles é desconhecida. Quem coloca na fila é o coordenador.

### 4.7 Verificação depois da migração

Cada consulta abaixo precisa retornar **0**. Rodar no banco local, com os seeds, antes de aprovar o PR de cada migração.

```sql
-- V17: estudo sem o responsável como membro
SELECT COUNT(*) FROM estudo e
 WHERE NOT EXISTS (SELECT 1 FROM membro_estudo m
                    WHERE m.estudo_id = e.id AND m.usuario_id = e.responsavel_id AND m.papel = 'PESQUISADOR');

-- V17: vínculo com papel diferente do perfil
SELECT COUNT(*) FROM membro_estudo m JOIN usuario u ON u.id = m.usuario_id WHERE u.perfil <> m.papel;

-- V19: retirada aprovada que não foi efetivada (o fluxo atual sempre aplica na aprovação)
SELECT COUNT(*) FROM solicitacao WHERE tipo = 'RETIRADA' AND status = 'APROVADA';

-- V19: reagendamento pendente de visita que não está agendada
SELECT COUNT(*) FROM solicitacao s JOIN visita v ON v.id = s.visita_id
 WHERE s.tipo = 'REAGENDAMENTO' AND s.status = 'PENDENTE' AND v.status <> 'AGENDADA';

-- V20: atividade sem versão 1
SELECT COUNT(*) FROM atividade a
 WHERE NOT EXISTS (SELECT 1 FROM atividade_versao av WHERE av.atividade_id = a.id AND av.versao = 1);

-- V20: resultado registrado antes da versão a que aponta
SELECT COUNT(*) FROM resultado_atividade r JOIN atividade_versao av ON av.id = r.atividade_versao_id
 WHERE r.registrado_em < av.vigente_desde;
```

Também é preciso conferir que nada se perdeu: as contagens de `estudo`, `visita`, `solicitacao`, `atividade` e `resultado_atividade` antes e depois da migração são iguais.

### 4.8 Volta atrás

O Flyway Community não tem `undo`. Se uma migração der problema na develop, o caminho é **uma migração nova** que desfaz o que deu errado, nunca editar a que já rodou. Para um banco local, o caminho é `docker compose down -v` só no projeto `clinicalstudypb-esw`, recriando os dados pelos seeds. O que cada migração precisa desfazer:

| Versão | Para desfazer |
|---|---|
| V17 | `DROP TABLE membro_estudo` (o `estudo.responsavel_id` não foi tocado) |
| V18 | `DROP TABLE historico_horario_visita`; `DROP COLUMN duracao_minutos` nas duas tabelas |
| V19 | EFETIVADA volta para APROVADA, ENCERRADA volta para PENDENTE (limpando `decidida_em` e `justificativa`), recriar os CHECKs da V15 e `DROP COLUMN efetivada_em` |
| V20 | `DROP COLUMN atividade_versao_id, valor_numerico` em `resultado_atividade`; `DROP TABLE atividade_versao` |
| V21, V22 | `DROP TABLE` (e `DROP CONSTRAINT uk_candidato_id_estudo` na V22) |

---

## 5. O que não muda

- `estudo.responsavel_id`, `atividade.descricao`, `resultado_atividade.resultado` e o único `(visita_id, atividade_id)` continuam como estão.
- `solicitacao` continua sendo uma tabela só, e os valores PENDENTE, APROVADA e RECUSADA continuam valendo para os dois tipos.
- Os CHECKs de status da `visita` e do `candidato` não mudam. A lista de espera tem o próprio status e não altera o `candidato.status`.
- As migrações V1 a V16 não são editadas.
