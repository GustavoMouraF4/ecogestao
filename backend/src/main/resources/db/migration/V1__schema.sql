-- EcoGestão MVP — esquema (SPEC, seção 5).
-- Cada bloco pertence a um módulo. Regra de isolamento: um módulo só lê as próprias tabelas;
-- as chaves estrangeiras entre blocos existem apenas para integridade referencial.
-- Tabelas marcadas com (+) não constam da seção 5 e são projeções/controles internos do módulo.

CREATE EXTENSION IF NOT EXISTS postgis;

-- ============================================================ cadastro
CREATE TABLE usuario (
    id          BIGSERIAL PRIMARY KEY,
    nome        VARCHAR(120) NOT NULL,
    email       VARCHAR(160) NOT NULL UNIQUE,
    senha_hash  VARCHAR(100) NOT NULL,
    papel       VARCHAR(20)  NOT NULL CHECK (papel IN ('CIDADAO', 'COOPERATIVA', 'PREFEITURA')),
    bairro      VARCHAR(80),
    criado_em   TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE endereco (
    id           BIGSERIAL PRIMARY KEY,
    usuario_id   BIGINT       NOT NULL REFERENCES usuario (id),
    logradouro   VARCHAR(160) NOT NULL,
    numero       VARCHAR(20)  NOT NULL,
    bairro       VARCHAR(80)  NOT NULL,
    localizacao  GEOGRAPHY(POINT, 4326) NOT NULL
);
CREATE INDEX endereco_usuario_idx ON endereco (usuario_id);
CREATE INDEX endereco_localizacao_idx ON endereco USING GIST (localizacao);

-- ============================================================ agendamento
CREATE TABLE agendamento (
    id               BIGSERIAL PRIMARY KEY,
    cidadao_id       BIGINT      NOT NULL REFERENCES usuario (id),
    endereco_id      BIGINT      NOT NULL REFERENCES endereco (id),
    data_solicitada  DATE        NOT NULL,
    janela_inicio    TIME        NOT NULL,
    janela_fim       TIME        NOT NULL,
    status           VARCHAR(20) NOT NULL CHECK (status IN ('PENDENTE', 'ROTEIRIZADO', 'ATENDIDO', 'CANCELADO')),
    peso_estimado_kg NUMERIC(8, 2),  -- (+) usado na lista de paradas da cooperativa
    criado_em        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX agendamento_cidadao_idx ON agendamento (cidadao_id);
CREATE INDEX agendamento_data_idx ON agendamento (data_solicitada, status);

CREATE TABLE agendamento_material (
    agendamento_id BIGINT      NOT NULL REFERENCES agendamento (id),
    material       VARCHAR(20) NOT NULL CHECK (material IN ('PAPEL', 'PLASTICO', 'VIDRO', 'METAL', 'ORGANICO')),
    PRIMARY KEY (agendamento_id, material)
);

-- ============================================================ rotas
CREATE TABLE veiculo (
    id             BIGSERIAL PRIMARY KEY,
    cooperativa_id BIGINT        NOT NULL REFERENCES usuario (id),
    placa          VARCHAR(10)   NOT NULL UNIQUE,
    capacidade_kg  NUMERIC(8, 2) NOT NULL
);

-- (+) fila de pendentes do módulo de rotas, alimentada pelo evento AgendamentoCriado
CREATE TABLE fila_rota (
    agendamento_id   BIGINT           PRIMARY KEY,
    cidadao_id       BIGINT           NOT NULL,
    data             DATE             NOT NULL,
    bairro           VARCHAR(80)      NOT NULL,
    logradouro       VARCHAR(160)     NOT NULL,
    numero           VARCHAR(20)      NOT NULL,
    lat              DOUBLE PRECISION NOT NULL,
    lon              DOUBLE PRECISION NOT NULL,
    materiais        VARCHAR(120)     NOT NULL,
    peso_estimado_kg NUMERIC(8, 2),
    roteirizado      BOOLEAN          NOT NULL DEFAULT FALSE
);
CREATE INDEX fila_rota_data_idx ON fila_rota (data, roteirizado);

CREATE TABLE rota (
    id             BIGSERIAL PRIMARY KEY,
    cooperativa_id BIGINT        NOT NULL REFERENCES usuario (id),
    veiculo_id     BIGINT        NOT NULL REFERENCES veiculo (id),
    data           DATE          NOT NULL,
    distancia_km   NUMERIC(8, 3) NOT NULL,
    status         VARCHAR(20)   NOT NULL CHECK (status IN ('PLANEJADA', 'EM_EXECUCAO', 'CONCLUIDA')),
    gerada_em      TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX rota_coop_data_idx ON rota (cooperativa_id, data);

CREATE TABLE parada (
    id             BIGSERIAL PRIMARY KEY,
    rota_id        BIGINT      NOT NULL REFERENCES rota (id),
    agendamento_id BIGINT      NOT NULL REFERENCES agendamento (id),
    ordem          INT         NOT NULL,
    status         VARCHAR(20) NOT NULL CHECK (status IN ('PENDENTE', 'COLETADO', 'NAO_ATENDIDO')),
    UNIQUE (rota_id, ordem)
);

-- ============================================================ coleta
CREATE TABLE coleta (
    id             BIGSERIAL PRIMARY KEY,
    parada_id      BIGINT        NOT NULL UNIQUE REFERENCES parada (id),
    cooperativa_id BIGINT        NOT NULL REFERENCES usuario (id),
    registrada_em  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    peso_total_kg  NUMERIC(8, 2) NOT NULL
);

CREATE TABLE coleta_item (
    coleta_id BIGINT        NOT NULL REFERENCES coleta (id),
    material  VARCHAR(20)   NOT NULL CHECK (material IN ('PAPEL', 'PLASTICO', 'VIDRO', 'METAL', 'ORGANICO')),
    peso_kg   NUMERIC(8, 2) NOT NULL CHECK (peso_kg > 0),
    PRIMARY KEY (coleta_id, material)
);

-- ============================================================ gamificacao
CREATE TABLE saldo_cidadao (
    cidadao_id        BIGINT         PRIMARY KEY REFERENCES usuario (id),
    pontos            INT            NOT NULL DEFAULT 0,   -- acumulados; definem o nível
    pontos_resgatados INT            NOT NULL DEFAULT 0,   -- (+) gastos em resgates
    nivel             INT            NOT NULL DEFAULT 1,
    kg_acumulado      NUMERIC(10, 2) NOT NULL DEFAULT 0,
    coletas           INT            NOT NULL DEFAULT 0,   -- (+)
    ofensiva_dias     INT            NOT NULL DEFAULT 0,
    ultima_atividade  TIMESTAMPTZ
);

-- idempotência do consumidor de ColetaRegistrada (SPEC 4.1)
CREATE TABLE evento_processado (
    evento_id     UUID        PRIMARY KEY,
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE missao (
    id                BIGSERIAL PRIMARY KEY,
    titulo            VARCHAR(120)  NOT NULL,
    tipo              VARCHAR(30)   NOT NULL CHECK (tipo IN ('MATERIAIS_DISTINTOS', 'KG_ENTREGUES', 'CONVITE')),
    meta              NUMERIC(8, 2) NOT NULL,
    pontos_recompensa INT           NOT NULL,
    semana_ref        DATE          NOT NULL,
    UNIQUE (tipo, semana_ref)
);

CREATE TABLE missao_progresso (
    cidadao_id   BIGINT        NOT NULL REFERENCES usuario (id),
    missao_id    BIGINT        NOT NULL REFERENCES missao (id),
    progresso    NUMERIC(8, 2) NOT NULL DEFAULT 0,
    concluida_em TIMESTAMPTZ,
    PRIMARY KEY (cidadao_id, missao_id)
);

-- (+) materiais já entregues na semana, para a missão de materiais distintos
CREATE TABLE missao_material (
    cidadao_id BIGINT      NOT NULL,
    missao_id  BIGINT      NOT NULL REFERENCES missao (id),
    material   VARCHAR(20) NOT NULL,
    PRIMARY KEY (cidadao_id, missao_id, material)
);

CREATE TABLE conquista (
    id        BIGSERIAL PRIMARY KEY,
    codigo    VARCHAR(40)  NOT NULL UNIQUE,
    titulo    VARCHAR(80)  NOT NULL,
    descricao VARCHAR(200) NOT NULL,
    ordem     INT          NOT NULL
);

CREATE TABLE conquista_obtida (
    cidadao_id   BIGINT      NOT NULL REFERENCES usuario (id),
    conquista_id BIGINT      NOT NULL REFERENCES conquista (id),
    obtida_em    TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (cidadao_id, conquista_id)
);

CREATE TABLE recompensa (
    id           BIGSERIAL PRIMARY KEY,
    titulo       VARCHAR(120) NOT NULL,
    descricao    VARCHAR(240) NOT NULL,
    custo_pontos INT          NOT NULL CHECK (custo_pontos > 0),
    parceiro     VARCHAR(120) NOT NULL,
    ativo        BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE resgate (
    id            BIGSERIAL PRIMARY KEY,
    cidadao_id    BIGINT      NOT NULL REFERENCES usuario (id),
    recompensa_id BIGINT      NOT NULL REFERENCES recompensa (id),
    resgatado_em  TIMESTAMPTZ NOT NULL DEFAULT now(),
    codigo        VARCHAR(20) NOT NULL UNIQUE
);

-- (+) kg entregues no mês, por bairro, para o ranking do bairro
CREATE TABLE ranking_mensal (
    cidadao_id BIGINT         NOT NULL,
    mes_ref    DATE           NOT NULL,
    bairro     VARCHAR(80)    NOT NULL,
    kg         NUMERIC(10, 2) NOT NULL DEFAULT 0,
    PRIMARY KEY (cidadao_id, mes_ref)
);
CREATE INDEX ranking_bairro_idx ON ranking_mensal (bairro, mes_ref, kg DESC);

-- ============================================================ indicadores
CREATE TABLE agregado_bairro (
    bairro               VARCHAR(80)    NOT NULL,
    mes_ref              DATE           NOT NULL,
    massa_kg             NUMERIC(12, 2) NOT NULL DEFAULT 0,
    domicilios_atendidos INT            NOT NULL DEFAULT 0,
    domicilios_total     INT            NOT NULL DEFAULT 0,
    PRIMARY KEY (bairro, mes_ref)
);

CREATE TABLE agregado_cooperativa (
    cooperativa_id BIGINT         NOT NULL REFERENCES usuario (id),
    mes_ref        DATE           NOT NULL,
    coletas        INT            NOT NULL DEFAULT 0,
    massa_kg       NUMERIC(12, 2) NOT NULL DEFAULT 0,
    km_rodados     NUMERIC(10, 2) NOT NULL DEFAULT 0,   -- (+) base do custo por tonelada
    PRIMARY KEY (cooperativa_id, mes_ref)
);

-- (+) massa por material, base do relatório CONSEMA
CREATE TABLE agregado_material (
    bairro   VARCHAR(80)    NOT NULL,
    mes_ref  DATE           NOT NULL,
    material VARCHAR(20)    NOT NULL,
    massa_kg NUMERIC(12, 2) NOT NULL DEFAULT 0,
    PRIMARY KEY (bairro, mes_ref, material)
);

-- (+) massa e coletas por dia (mostra no painel o que foi registrado hoje)
CREATE TABLE agregado_dia (
    dia      DATE           PRIMARY KEY,
    coletas  INT            NOT NULL DEFAULT 0,
    massa_kg NUMERIC(12, 2) NOT NULL DEFAULT 0
);

-- (+) domicílios já contados como atendidos no mês
CREATE TABLE domicilio_atendido (
    cidadao_id BIGINT      NOT NULL,
    mes_ref    DATE        NOT NULL,
    bairro     VARCHAR(80) NOT NULL,
    PRIMARY KEY (cidadao_id, mes_ref)
);

-- (+) cidadãos com ao menos um crédito de pontos no mês
CREATE TABLE cidadao_ativo (
    cidadao_id BIGINT NOT NULL,
    mes_ref    DATE   NOT NULL,
    PRIMARY KEY (cidadao_id, mes_ref)
);

-- (+) idempotência dos consumidores de indicadores
CREATE TABLE indicador_evento_processado (
    evento_id     UUID        PRIMARY KEY,
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
