# Gap Radar, etapa 5: preparar e painel da vaga — Plano

**Objetivo:** para cada vaga e cada pessoa, o Radar prepara o material da candidatura (currículo adaptado, respostas, e-mail, cola de entrevista e as 3 habilidades da Gupy). A pessoa revisa e envia; o Radar nunca envia nada.

**Base:** o módulo `preparar` do `gutubir/radar-vagas` (`PreparoService`, `MontadorCurriculo`, `EscritorRespostas`, `EmailCandidatura`, `ResumoEntrevista`, `SugestaoGupy`, `ProjetoMaisProximo`, `SelecaoHabilidades`). O código vem para cá adaptado a duas pessoas e ao Postgres, com os testes dele.

**Já existe (etapa 4):** `ClienteClaude` (sem chave, `disponivel()` é false), `ChecagemVerdade` (descarta texto com tecnologia fora do perfil) e `LeitorCarreira` (PDF → experiências e projetos). PDF ATS simples em `GET /api/vagas/{id}/candidaturas/{pessoa}/pdf`.

## Regras que valem para todos os blocos

- **Contrato primeiro:** o PR da API (endpoint + OpenAPI + testes) entra na `main` antes do PR da tela. O front gera o cliente do OpenAPI.
- **Regra de ouro:** todo texto que sai da IA passa pela `ChecagemVerdade`. Se reprovar, o bloco volta o texto sem IA com `[COMPLETAR]` e um aviso.
- **Sem chave de IA:** cada bloco tem uma versão sem IA (modelo de texto com `[COMPLETAR]`), e a resposta traz `usouIa: false`.
- **Por pessoa:** tudo é por `{pessoa}` (DIEGO ou RAFAEL), usando o perfil dela (GitHub + PDF de carreira).
- **"Salvar em pasta" vira "baixar":** nada é gravado em disco; o que precisa durar vai para o schema `app`.
- **Custo:** cada chamada à IA usa `maxTokens` baixo e só acontece quando a pessoa pede (botão), nunca na coleta.

## Bloco 0 — Guardar a carreira lida do PDF (fecha a etapa 4)

- Migração `V2__carreira.sql`: tabela `app.pessoa_carreira (pessoa PK, json, lido_em)`.
- `POST /api/perfis/{pessoa}/carreira/ler` roda o `LeitorCarreira` e grava; `GET /api/perfis/{pessoa}/carreira` devolve experiências e projetos.
- Tela: em Perfis, botão "Ler carreira do PDF" e a lista de experiências e projetos.
- Depende da chave da Anthropic no Secret (#39) e dos PDFs (#43).

## Bloco 1 — Currículo adaptado à vaga

- Monta o currículo da pessoa para a vaga: habilidades pedidas primeiro, projeto mais próximo da vaga em destaque, experiências da carreira (bloco 0).
- `GET /api/vagas/{id}/preparo/{pessoa}/curriculo.pdf` (baixar). Sem IA: o layout é o mesmo e o resumo vem com `[COMPLETAR]`.
- Tela: no detalhe da vaga, "Baixar currículo para esta vaga".

## Bloco 2 — Respostas prontas e pergunta colada

- Perguntas padrão da vaga (pretensão salarial, por que esta empresa, experiência com a stack) e uma pergunta colada pela pessoa.
- Migração: `app.preparo_resposta (id, vaga_id, pessoa, pergunta, resposta, usou_ia, criado_em)`.
- `POST /api/vagas/{id}/preparo/{pessoa}/respostas` (gera as padrão), `POST .../respostas/pergunta` (`{pergunta}`), `GET .../respostas`.
- Tela: lista de respostas com "copiar" e um campo para colar a pergunta.

## Bloco 3 — Rascunho de e-mail e cola de entrevista

- `GET /api/vagas/{id}/preparo/{pessoa}/email`: destinatário (se a vaga tiver), assunto e texto. O Radar não envia.
- `GET /api/vagas/{id}/preparo/{pessoa}/entrevista`: o que a vaga pede, diferenciais, o que citar (projetos e experiências) e o que revisar (os gaps).
- Tela: dois painéis no detalhe da vaga, com "copiar".

## Bloco 4 — 3 habilidades da Gupy

- `POST /api/vagas/{id}/preparo/{pessoa}/gupy` com a lista de habilidades que a Gupy oferece; devolve as 3 escolhas com o motivo.
- Sem IA: escolhe pelo match (habilidade pedida pela vaga e presente no perfil).
- Tela: campo para colar as opções e a resposta com as 3.

## Cards (um bloco por vez, nesta ordem)

| Bloco | API (contrato + código) | Tela (Angular) |
|---|---|---|
| 0 Carreira | Rafael | Diego |
| 1 Currículo adaptado | Rafael | Diego |
| 2 Respostas | Rafael | Diego |
| 3 E-mail e entrevista | Rafael | Diego |
| 4 Gupy | Rafael | Diego |

## Pronto quando

- Cada bloco: `./mvnw test` verde na API, `npm test && npm run build` verde no Angular, prints do iPhone no PR da tela.
- Com e sem chave de IA, nenhum bloco quebra.
- `docs/MAPA.md` com as linhas da etapa 5 marcadas.

## Em aberto (decidir antes do bloco 2)

- Limite de gasto mensal com a IA e o que acontece quando ele acaba.
- Se as respostas geradas ficam guardadas para sempre ou só a última por pergunta.
