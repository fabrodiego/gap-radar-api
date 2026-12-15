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

INSERT INTO pessoa_perfil (pessoa, nome) VALUES ('DIEGO', 'Diego');
INSERT INTO pessoa_perfil (pessoa, nome) VALUES ('RAFAEL', 'Rafael');
