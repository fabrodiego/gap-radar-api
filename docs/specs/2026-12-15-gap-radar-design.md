# Gap Radar: design de migração e fluxo de trabalho

Data: 2026-12-15 (atualizado no mesmo dia com o estado real dos repos). Autores: Rafael (`gutubir`) e Diego (`fabrodiego`).
Status: **para aprovação dos dois**.

## 1. Intenção

O Gap Radar coleta vagas de TI, classifica pelo perfil de cada pessoa, mostra o que falta aprender (os "gaps") e prepara a candidatura.

Dois pontos de partida:
- `gutubir/radar-vagas`: app local (SQLite, uma pessoa) com o módulo **preparar** (currículo adaptado por vaga, respostas, e-mail, cola de entrevista, IA), Telegram e avisos.
- `fabrodiego/gap-radar-*`: versão em produção na VPS, para duas pessoas (perfis, match, candidaturas, dashboard, login, app no iPhone).

Objetivo: **trazer para o Gap Radar o que falta do projeto do Rafael**, trocar o frontend por **Angular**, e trabalhar em dupla sem commit incompleto e sem ninguém desenvolver em cima de código desatualizado.

## 2. Estado atual (verificado em 2026-12-15)

Três repos **públicos**, já separados pelo Diego:

| Repo | O que é hoje |
|---|---|
| `gap-radar-api` | Spring Boot 3, Java 17, `pom.xml` na raiz, pacote `dev.fabrodiego.gapradar.api`. Perfis (DIEGO e RAFAEL), match, candidaturas com PDF ATS, dashboard, relatório semanal, login por cookie. Swagger em `/docs`, OpenAPI em `/v3/api-docs`. Flyway no schema `app` |
| `gap-radar-collector` | Spring Boot 3, Java 17, pacote `dev.fabrodiego.gapradar.collector`. Coleta a cada 8 horas, limpeza de vagas encerradas, segmentos. Flyway no schema `coleta`. HTTP interno protegido por `X-Collector-Token` |
| `gap-radar-frontend` | React 19 + Vite + TypeScript, servido por nginx. **Será substituído por Angular** |

**Como os repos se falam:** um Postgres só, dois schemas. O collector escreve em `coleta.vaga` e `coleta.execucao`. A API **lê** `coleta.vaga` (somente leitura) e guarda o que é do usuário no schema `app` (situação da vaga, etapas, perfis, candidaturas). Para "Buscar agora", status da coleta e "Colar vaga", a API chama o collector por HTTP interno (`POST /internal/coletar`, `GET /internal/execucoes/ultima`, `POST /internal/importar`). O frontend fala só com a API (`/api`).

**Baseline de testes:** API e frontend passam. Collector: 150 de 154 passam no Windows do Rafael; os 4 que falham (`InternoControllerTest`, "Unable to establish loopback connection") parecem problema de rede local. O CI em Linux decide; não mexer nos testes para "consertar".

## 3. Objetivos, não objetivos, anti-objetivos

**Objetivos**
1. As funcionalidades do repo do Rafael existem no Gap Radar (exceto as descartadas na seção 7).
2. Frontend em Angular com paridade das telas atuais, e depois as telas novas.
3. Nada entra no `main` sem PR, testes verdes e branch atualizada.
4. O perfil de cada pessoa vem do **GitHub (currículo técnico)** e do **PDF (carreira)**.

**Não objetivos**
- Enviar candidatura ou e-mail sozinho. O Radar prepara, a pessoa revisa e envia.
- Contornar bloqueio ou login de sites de vagas.
- Publicar como open source com doações (é outro projeto, a API de vagas do LinkedIn).
- Monorepo.

**Anti-objetivos (falha mesmo que "funcione")**
- `main` quebrado indo para produção.
- Currículo ou resposta citando tecnologia que a pessoa não tem.
- Segredo, dump, PDF de currículo ou dado pessoal em repo público.

## 4. Restrições

- Produção: VPS com Kubernetes, runner `self-hosted` por repo, imagem no `ghcr.io`, `concurrency: deploy`.
- Repos públicos: branch protection e rulesets estão disponíveis (a API de rulesets respondeu 200). Só o Diego (admin) configura.
- Repo público: workflow de PR nunca roda em runner `self-hosted`; sem `pull_request_target`; secret scanning e push protection ligados.
- IA exige chave da Anthropic em secret do Kubernetes e tem custo por uso.
- Os PDFs de carreira serão enviados pelo Rafael depois.
- Commits e PRs de cada pessoa aparecem só no nome dela, com e-mail noreply do GitHub; sem menção a assistente de IA.

## 5. Abordagens consideradas

**Fluxo de trabalho:** A (só combinados), **B (combinados + travas: branch protegida, CI, PR com checklist, deploy só com CI verde)**, C (B + monorepo). Escolha do Rafael: **B**. C contraria a divisão em três repos.

**Frontend em Angular:**
- **Reescrita gradual (escolhida como proposta):** o React atual segue em produção; o Angular nasce no mesmo repo (`gap-radar-frontend`, em pasta própria) e vai ganhando telas até ter paridade; então o React sai. Prós: nunca fica sem tela; dá para comparar lado a lado. Contra: dois frontends por um tempo.
- Reescrita de uma vez: mais limpa, mas deixa o app sem evolução até terminar.
- Novo repo para o Angular: contraria os três repos já criados.

## 6. Decisões

**Do Rafael e do Diego**
- Perfil por pessoa: GitHub + PDF de carreira (não `perfil.yaml`).
- Telegram avisa **por vaga, no geral**, não por perfil.
- Fluxo de trabalho B.
- Frontend em **Angular**.
- Arquitetura atual (um Postgres, schemas `coleta` e `app`, HTTP interno com token) é mantida; substitui a ideia de "collector envia vagas para a API".

**Minhas chamadas (confirmar ou corrigir)**
- **Contrato entre os repos:** (a) OpenAPI da API (`/v3/api-docs`), de onde o Angular gera o cliente tipado; (b) as rotas `/internal/*` do collector, documentadas no README dele; (c) o schema `coleta`, versionado pelo Flyway do collector. Mudança em qualquer um dos três vai no PR com a checklist "contrato mudou".
- **Angular:** versão estável vigente na hora de criar o projeto; componentes standalone e signals; PWA com service worker para manter o app instalável no iPhone; cliente gerado do OpenAPI; mesma imagem nginx do frontend atual.
- **Telegram (etapa 6):** um bot, em um grupo com os dois, dentro da **API** (ela é dona de candidaturas e status). A API detecta vagas novas lendo `coleta.vaga` (uma tabela `app.aviso` guarda o que já foi avisado). Botões: "Candidatei (Rafael)", "Candidatei (Diego)", "Descartar", "Currículo". Descartar vale para os dois. Decidir de verdade no plano da etapa 6.
- **Sem chave de IA:** entrega só o PDF ATS simples e rascunhos com `[COMPLETAR]`.
- **Dados do Rafael:** migração única do SQLite para o Postgres (vagas em `coleta.vaga`; status, etapas e candidaturas no schema `app`), rodada pelo Rafael. O dump não vai para o Git.
- **Merge:** quem abre o PR não faz o merge dele; a outra pessoa revisa e mergeia. Hoje o Diego mergeia os próprios PRs, então é uma mudança de hábito.
- **Branches e merge:** merge commit, sem squash, e **sem apagar branches** (ficam no histórico; decisão de 2026-12-15). Texto de commit e PR em primeira pessoa.
- **Frontend em Angular:** confirmado por Rafael e Diego em 2026-12-15. A UI/UX da coleta (última e próxima coleta, progresso) fica para depois da etapa 1 e vira a primeira tela do Angular.

## 7. Mapa de funcionalidades

| Funcionalidade | Rafael | Gap Radar hoje | Destino |
|---|---|---|---|
| Coleta (Gupy, InHire, Greenhouse, Lever, Enlizt, Programathor, Remotar, Trampos, GitHub, JSearch) | sim | **feito** | collector |
| Importar vaga colada, fechar encerradas, classificar, segmentos | sim | **feito** | collector (API repassa) |
| Salário estimado, skills da vaga, relatório semanal, links de busca | sim | **feito** | api |
| Perfis por pessoa, match, candidatura por pessoa, dashboard | não | **feito** | api |
| Login, app no iPhone, Swagger, deploy em containers | não | **feito** | api + frontend |
| Currículo PDF ATS genérico | não | **feito** | api |
| Telas atuais em Angular | não | só em React | frontend (etapa 2) |
| **Currículo PDF adaptado à vaga** (layout próprio, reordena habilidades e projetos, projeto mais próximo) | sim | falta | api (etapa 5) |
| **Leitor do PDF de carreira → experiências e projetos** | não | falta | api (etapa 4, novo) |
| **Cliente Claude e checagem de verdade** | sim | falta | api (etapa 4) |
| **Respostas prontas e pergunta colada** | sim | falta | api + frontend (etapa 5) |
| **Rascunho de e-mail, cola de entrevista, 3 habilidades da Gupy** | sim | falta | api + frontend (etapa 5) |
| **Bot do Telegram, lembretes, avisos Telegram/Discord** | sim | falta | api (etapa 6) |
| **Grupos do Telegram como fonte (Python/Telethon)** | sim | falta | collector (etapa 7) |
| Notificação do Windows, túnel Cloudflare, abrir pasta | sim | n/a | **descartado** |
| Salvar PDF em pasta | sim | n/a | vira "baixar PDF" |

## 8. Ordem de migração

1. **Travas e CI** nos três repos (seção 9) e estes documentos no repo da API.
2. **Frontend em Angular:** criar o projeto, paridade das telas (login, feed e filtros, colar vaga, painel da vaga, match e candidaturas, perfis, dashboard, relatório semanal), PWA, cliente gerado do OpenAPI, Dockerfile e deploy; depois retirar o React. *(A separação dos repos, que antes era esta etapa, o Diego já fez.)*
3. **Migrar os dados do Rafael** para o Postgres.
4. **Base de IA e carreira:** cliente Claude, chave na VPS, checagem de verdade, leitor do PDF de carreira.
5. **Preparar e painel da vaga:** currículo adaptado, respostas, e-mail, entrevista, habilidades da Gupy (backend e telas Angular). "Salvar PDF em pasta" vira "baixar PDF".
6. **Avisos:** bot do Telegram, lembretes, Telegram e Discord.
7. **Grupos do Telegram no collector**, por último (exige login na conta dentro da VPS).

Um plano por etapa, escrito quando a anterior terminar. Testes do repo do Rafael (`preparar`, `telegram`, coleta) vêm junto com o código.

## 9. Fluxo de trabalho (opção B)

- **`main` protegido:** só entra por PR; checks obrigatórios `testes`, `titulo`, `branch-atualizada`; branch atualizada com o `main`; uma aprovação da outra pessoa; sem force push; merge commit e branches mantidas.
- **CI no PR:** API e collector rodam `./mvnw -B test`; frontend roda lint e build (hoje React; troca para Angular na etapa 2).
- **Deploy:** só depois do CI verde no `main`. Hoje o deploy roda direto no push, sem teste.
- **Commits e PRs:** título `feat:`, `fix:`, `docs:`, `ci:`, `chore:`, `refactor:`, `test:`, `perf:` (o CI confere). Modelo de PR com checklist: o que mudou, como testar, contrato mudou, variável nova, segredo.
- **Rotina:** `git pull --rebase` antes de criar branch; branches curtas; `CONTRIBUTING.md`; `.env.example` por repo.
- **Documentação viva:** mapa de funcionalidades como checklist no repo da API; cada PR de funcionalidade marca a linha que implementa.

## 10. Riscos

- Reescrever em Angular é trabalho grande; a paridade de telas pode atrasar as funcionalidades novas. Mitigação: React segue em produção e nenhuma tela nova nasce nele.
- Qualidade do leitor de PDF: depende do formato. Os PDFs dos dois entram como casos de teste.
- Custo e limite da API da Anthropic.
- Sessão do Telethon na VPS precisa ficar em secret.
- Collector: teste `InternoControllerTest` falhando no Windows do Rafael; se também falhar no CI Linux, é bug real e o Diego decide.

## 11. Deixado para quem for construir

Versão exata do Angular e do gerador de cliente; nomes dos endpoints novos; prompts e limites da IA; estrutura de pastas do Angular dentro do repo do frontend.
