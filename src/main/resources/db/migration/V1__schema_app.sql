-- Schema "app": dono é a API. As vagas ficam em coleta.vaga (do collector); aqui só o que é do usuário.

-- Situação da vaga definida pelo usuário (sem linha = NOVA).
CREATE TABLE vaga_situacao (
  vaga_id TEXT PRIMARY KEY,
  status TEXT NOT NULL,
  atualizado_em BIGINT NOT NULL
);

CREATE TABLE etapa (
  vaga_id TEXT NOT NULL,
  status TEXT NOT NULL,
  quando BIGINT NOT NULL
);

CREATE TABLE lembrete (
  vaga_id TEXT NOT NULL,
  tipo TEXT NOT NULL,
  quando BIGINT NOT NULL
);

CREATE TABLE pessoa_perfil (
  pessoa TEXT PRIMARY KEY,
  nome TEXT NOT NULL,
  linkedin_url TEXT,
  github_usuario TEXT,
  atualizado_em BIGINT
);

-- tipo: CURRICULO, LINKEDIN_PDF ou GITHUB (linguagens e topics dos repositórios)
CREATE TABLE pessoa_texto (
  pessoa TEXT NOT NULL,
  tipo TEXT NOT NULL,
  texto TEXT NOT NULL,
  atualizado_em BIGINT NOT NULL,
  PRIMARY KEY (pessoa, tipo)
);

-- Uma candidatura por vaga e pessoa; o PDF ATS gerado fica junto.
CREATE TABLE candidatura (
  vaga_id TEXT NOT NULL,
  pessoa TEXT NOT NULL,
  status TEXT NOT NULL,
  iniciada_em BIGINT NOT NULL,
  concluida_em BIGINT,
  pdf BYTEA,
  PRIMARY KEY (vaga_id, pessoa)
);

INSERT INTO pessoa_perfil (pessoa, nome) VALUES ('DIEGO', 'Diego');
INSERT INTO pessoa_perfil (pessoa, nome) VALUES ('RAFAEL', 'Rafael');
