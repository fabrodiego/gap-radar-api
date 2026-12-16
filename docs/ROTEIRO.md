# Gap Radar: roteiro de Rafael e Diego

Atualizado em 2026-12-15. Este documento diz **quem faz o quê e em que ordem**. O combinado de regras está no `GUIA-GAP-RADAR.md` (que vira o `CLAUDE.md` de cada repo) e o design completo em `2026-12-15-gap-radar-design.md`.

> **Para a divisão detalhada por task, repo e arquivo, use `RELATORIO-FINAL-E-TASKS.md`; ele vale sobre este roteiro.**
>
> **A divisão abaixo é uma proposta.** Eu a montei olhando quem já domina cada parte: o Diego é dono da VPS, dos segredos e do frontend atual; o Rafael é autor do código antigo de IA, currículo e Telegram. Ajustem o que não fizer sentido. A decisão é de vocês dois.

## 1. Ideia geral

- Três repos permitem trabalhar **em paralelo**, desde que cada um mexa em um repo diferente e o contrato entre eles seja combinado antes (OpenAPI da API, rotas `/internal/*` do collector, schema `coleta`).
- Dividimos por **camada**: quem escreve o backend de uma funcionalidade publica o contrato primeiro; quem faz a tela consome esse contrato.
- Toda etapa começa com um **plano escrito** (um arquivo em `docs/plans/` da API), aprovado pelos dois, e termina com a linha correspondente marcada em `docs/MAPA.md`.

## 2. Mapa das etapas e dos donos (proposta)

| Etapa | O que é | Rafael | Diego |
|---|---|---|---|
| 1 | Travas e CI nos três repos | Escreve e abre os PRs (modelo de PR, CI, checks, deploy condicionado) | Revisa e faz o merge; configura o GitHub (secret scanning, branch protection) |
| 2 | Frontend em Angular | PR pequeno na API com `proximaEm`; telas: Colar vaga, Coleta (UI/UX), Relatório, Dashboard | Cria o projeto Angular, PWA, cliente OpenAPI, Dockerfile e deploy; telas: Login, Feed, Detalhe, Perfis, Match/Candidaturas |
| 3 | Migrar os dados do Rafael (SQLite → Postgres) | Escreve e roda o script; manda os PDFs de carreira | Dá o acesso ao banco de produção e confere o resultado |
| 4 | Base de IA e de carreira | Porta o cliente Claude e a checagem de verdade; constrói o leitor do PDF de carreira | Coloca a chave da Anthropic nos secrets da VPS; revisa |
| 5 | "Preparar" (currículo adaptado, respostas, e-mail, entrevista, habilidades da Gupy) | Backend: portar o `preparar` do `radar-vagas` para a API | Telas Angular dos blocos, consumindo o contrato que o Rafael publicar |
| 6 | Avisos (Telegram, lembretes, Discord) | Porta o bot e os lembretes | Cria o bot e o grupo do Telegram, guarda o token nos secrets; decide onde o bot mora |
| 7 | Grupos do Telegram no collector | Porta o leitor (Python/Telethon) | Prepara a sessão do Telethon na VPS |

## 3. Ordem de trabalho (em ondas)

O símbolo ‖ quer dizer "pode andar ao mesmo tempo".

**Onda 0 — agora: etapa 1 (travas e CI)**
1. Rafael abre os PRs da Task 1: [API #19](https://github.com/fabrodiego/gap-radar-api/pull/19), [collector #5](https://github.com/fabrodiego/gap-radar-collector/pull/5), [frontend #7](https://github.com/fabrodiego/gap-radar-frontend/pull/7). *(feito)*
2. Diego revisa e faz o merge.
3. Rafael abre, nesta ordem: CI (Task 2), checagens de PR (Task 3), deploy só com CI verde (Task 4), documentação (Task 5). Cada uma entra na `main` antes da seguinte.
4. Diego liga secret scanning e push protection, e depois ativa a branch protection com os checks `testes`, `titulo` e `branch-atualizada`.
5. O PR do `deploy.yml` mexe em produção: o Diego acompanha o primeiro deploy.

**Onda 1: etapa 2 (Angular) ‖ etapa 3 (dados)**
- Diego: cria o Angular no repo do frontend (pasta própria; o React segue no ar), PWA, cliente gerado do OpenAPI e deploy.
- Rafael: etapa 3 (migração dos dados) e o PR da API com `proximaEm` (próxima coleta automática).
- Antes de começar, os dois escrevem e aprovam o plano da etapa 2.

**Onda 2: paridade das telas ‖ etapa 4**
- As telas do React vão para o Angular, divididas como na tabela. O React sai quando houver paridade.
- Rafael começa o backend da etapa 4 quando terminar as suas telas. Para o leitor de PDF ele precisa dos PDFs de carreira atualizados dos dois.

**Onda 3: etapa 5 (preparar)**
- Rafael publica o contrato (OpenAPI) de cada bloco antes de implementar; o Diego faz a tela em cima desse contrato. Um bloco por vez: currículo adaptado, respostas, e-mail, entrevista, habilidades da Gupy.

**Onda 4: etapas 6 e 7**
- Telegram e avisos, depois os grupos do Telegram no collector.

## 4. Dependências que travam

| Para fazer... | Precisa de... |
|---|---|
| Qualquer coisa nova com checks | Etapa 1 no `main` |
| Telas em Angular | Projeto Angular criado e cliente OpenAPI funcionando |
| Etapa 4 (leitor de PDF) | PDFs de carreira dos dois |
| IA em produção | Chave da Anthropic nos secrets e um limite de gasto combinado |
| Etapa 5 nas telas | Contrato da API publicado pelo Rafael |
| Etapa 6 | Bot e grupo do Telegram criados, token nos secrets |

## 5. Como trabalhamos em dupla

- **Uma etapa por vez no plano.** Antes de começar uma etapa, escrevam o plano juntos (cada um com o seu Claude lendo o guia e o design) e aprovem.
- **Contrato primeiro.** Mudou endpoint, rota interna ou schema? O PR do contrato entra na `main` antes de alguém consumir.
- **PR pequeno e revisão em até um dia útil.** A outra pessoa revisa e faz o merge. Ninguém mergeia o próprio PR.
- **Branch atualizada.** `git pull --rebase` antes de começar e antes de abrir o PR; o CI avisa quando estiver atrasada.
- **Mensagens e PRs em primeira pessoa**, no nome de quem fez, sem menção a assistente de IA.
- **Quem muda o que o outro vê** (contrato, banco, deploy) avisa no PR e espera o ok.
- Ao final de cada etapa, marcar a linha em `docs/MAPA.md`.

## 6. Perguntas em aberto

1. **Quem faz o Angular?** A tabela supõe que o Diego cria o projeto e vocês dividem as telas. Se preferirem outra divisão, mexemos na onda 1.
2. **Onde mora o bot do Telegram?** Proposta: na API (ela é dona de candidaturas e status), detectando vagas novas lendo `coleta.vaga`. Decidir no plano da etapa 6.
3. **Limite de gasto da IA.** Quanto aceitam gastar por mês com a API da Anthropic? Define se as respostas e o currículo são gerados sob demanda ou só quando a pessoa pedir.
4. **PDFs de carreira.** O Rafael envia os dele; falta combinar quando o Diego envia o dele.
5. **E-mail antigo no histórico.** Cerca de 29 commits antigos têm o e-mail pessoal do Diego em repos públicos. Ficou como está, por decisão do Diego, e dá para rever a qualquer momento.
