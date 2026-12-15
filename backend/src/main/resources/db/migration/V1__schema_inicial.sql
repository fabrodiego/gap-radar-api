CREATE TABLE vaga (
  id TEXT PRIMARY KEY,
  fonte TEXT NOT NULL,
  titulo TEXT NOT NULL,
  empresa TEXT,
  cidade TEXT,
  uf TEXT,
  modelo TEXT,
  url TEXT NOT NULL,
  descricao TEXT,
  publicada_em BIGINT,
  coletada_em BIGINT NOT NULL,
  obrigatorias TEXT,
  desejaveis TEXT,
  faixa TEXT,
  faltando TEXT,
  status TEXT NOT NULL,
  chave TEXT,
  tambem_em TEXT,
  conferida_em BIGINT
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
