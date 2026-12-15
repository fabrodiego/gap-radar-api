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
