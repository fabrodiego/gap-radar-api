# Gap Radar, etapa 1: travas e CI — Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Nenhum código chega à produção sem passar por PR e testes verdes, e PR com branch desatualizada ou título fora do padrão fica vermelho, nos três repos.

**Architecture:** Cada repo ganha um `ci.yml` reutilizável (roda em PR e é chamado pelo `deploy.yml`, que só builda e faz deploy se o CI passar) e um `pr-checks.yml` idêntico nos três (título, branch atualizada, push direto no `main`). Depois que os checks existem, o Diego ativa a branch protection exigindo-os.

**Tech Stack:** GitHub Actions (CI em `ubuntu-latest`, deploy em `self-hosted`), Java 17 + Maven wrapper (API e collector), Node 22 + npm (frontend), `gh` CLI.

**Spec:** `C:\Users\Rafael Gutubir\OneDrive\Documentos\gap-radar\2026-12-15-gap-radar-design.md` (seções 2, 4, 8 etapa 1 e 9). Esta é a etapa 1 de 7; as outras terão planos próprios.

> **Agrupamento dos PRs (vale sobre a numeração abaixo):** para o Rafael e o Diego trabalharem em horários diferentes sem se travar, o `ci.yml` (Task 2) e a mudança do `deploy.yml` (Task 4) vão **no mesmo PR por repo**, e o `pr-checks.yml` (Task 3) em outro PR. Os dois PRs são independentes e podem ser mergeados em qualquer ordem. A Task 5 não edita o `README.md`. A divisão por pessoa está em `RELATORIO-FINAL-E-TASKS.md`.

## Global Constraints

- Repos **públicos** (verificado em 2026-12-15): `fabrodiego/gap-radar-api`, `fabrodiego/gap-radar-collector`, `fabrodiego/gap-radar-frontend`; branch padrão `main`. Dono `fabrodiego`; `gutubir` é colaborador com push, sem admin. Clones do Rafael em `C:\Users\Rafael Gutubir\projetos\<repo>`.
- `GET /repos/fabrodiego/<repo>/rulesets` responde 200: branch protection disponível, mas só o Diego (admin) configura.
- Todo trabalho vai por branch + PR; ninguém dá push no `main`; quem abre o PR não faz o merge dele. Merge com **merge commit** (sem squash) e **sem apagar a branch**. Texto de commit e de PR em primeira pessoa.
- Frontend será Angular (decidido). Nesta etapa o CI do frontend ainda cobre o React atual; a etapa 2 troca o job `testes`.
- **Identidade dos commits:** commits e PRs do Rafael aparecem só como `gutubir` (e-mail `145233293+gutubir@users.noreply.github.com`, já configurado localmente nos 3 clones). Nenhuma linha `Co-Authored-By`, nenhum "Generated with Claude Code", nenhuma menção a IA em commit, título ou descrição de PR. Conferir `git log -1 --format=fuller` antes de cada push.
- Título de commit e de PR: `feat|fix|docs|ci|chore|refactor|test|perf`, escopo opcional entre parênteses, `!` opcional, depois `: `.
- Comandos de teste: API e collector, na raiz do repo, `./mvnw -B test` (Java 17, H2 em modo PostgreSQL, sem variáveis de ambiente). Frontend: `npm ci`, `npm run lint`, `npm run build` (Node 22, igual ao Dockerfile).
- Nome do job de CI nos três repos: `testes` (é o nome que a branch protection vai exigir).
- Repo público: nenhum segredo, dump, PDF de currículo ou `perfil.yaml` real no Git; workflow de PR nunca roda em `self-hosted`; nenhum `pull_request_target`.
- Collector: `InternoControllerTest` (4 testes) falha no Windows do Rafael por "Unable to establish loopback connection". Não alterar esses testes; o CI em Linux decide.

## Review Focus

1. PR com título `feat(api)!: algo` (escopo e `!`) passa na checagem de título. Teste na Task 3.
2. PR cuja branch já contém um merge do `main` conta como atualizada. Teste na Task 3.
3. Merge feito pelo botão do GitHub (commit "Merge pull request #N") no `main` não acusa "push direto". Teste na Task 3.
4. CI roda limpo, sem banco real, rede ou segredo. Teste na Task 2.
5. Falha de teste não chega ao deploy: `workflow_dispatch` numa branch com teste quebrado termina sem rodar `build-e-deploy`. Teste na Task 4.
6. Commit do Rafael sem rastro de IA nem e-mail pessoal. Verificado na Task 1 (Step 6) e antes de cada push.

---

### Task 1: Documentos de fluxo nos três repos

**Files (em cada repo):**
- Create: `.github/pull_request_template.md`
- Create: `docs/CONTRIBUTING.md`
- Create: `.env.example`
- Create: `CLAUDE.md` (cópia de `gap-radar/GUIA-GAP-RADAR.md`)

**Interfaces:**
- Produces: `CONTRIBUTING.md` e modelo de PR, citados nas Tasks 5 e 6.

- [ ] **Step 1: Confirmar as variáveis de ambiente.** Em API e collector rodar `grep -rhoE 'getenv\("[A-Z_]+"\)|\$\{[A-Z_]+' src/main` e comparar com o README. Esperado: API usa `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `RADAR_SENHA`, `COLLECTOR_URL`, `COLLECTOR_TOKEN`, `RADAR_HOME`; collector usa `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `COLLECTOR_TOKEN`, `TZ`, `RADAR_HOME`, `JSEARCH_API_KEY`. Acrescentar qualquer outra que o grep achar.
- [ ] **Step 2: Criar `.env.example`** em cada repo com só os nomes e um comentário por variável (sem valores reais). Frontend: comentário dizendo que não usa variáveis; `/api` aponta para a API pelo proxy.
- [ ] **Step 3: Criar `.github/pull_request_template.md`** com as seções "O que mudou" e "Como testar" e a checklist: `Branch atualizada com o main`, `Testes passando`, `Contrato mudou? (OpenAPI, rotas /internal ou schema coleta)`, `Variável de ambiente nova? (está no .env.example)`, `Nenhum segredo no código`.
- [ ] **Step 4: Criar `docs/CONTRIBUTING.md`** com a rotina: `git switch main && git pull --rebase` antes da branch; nomes `feat/...`, `fix/...`, `docs/...`, `ci/...`; PR pequeno; título no padrão; a outra pessoa revisa e faz o merge; nunca push no `main`; commits só no nome de quem fez, sem menção a IA.
- [ ] **Step 5: Copiar o guia** `GUIA-GAP-RADAR.md` como `CLAUDE.md` na raiz de cada repo.
- [ ] **Step 6: Commit e PR.** Em `docs/fluxo-de-trabalho` de cada clone: `git add .github docs .env.example CLAUDE.md && git commit -m "docs: modelo de PR, CONTRIBUTING, .env.example e guia do projeto"`. Rodar `git log -1 --format=fuller` e conferir autor `gutubir <145233293+gutubir@users.noreply.github.com>` e corpo sem nenhuma linha extra. Push e `gh pr create` com a descrição escrita só no nome do Rafael. Esperado: 3 PRs abertos, aguardando o Diego.

### Task 2: CI reutilizável nos três repos

**Files:**
- Create: `gap-radar-api/.github/workflows/ci.yml`
- Create: `gap-radar-collector/.github/workflows/ci.yml`
- Create: `gap-radar-frontend/.github/workflows/ci.yml`

**Interfaces:**
- Produces: workflow `ci` (`on: pull_request` e `on: workflow_call`) com um job `testes` em cada repo. A Task 4 chama por `uses: ./.github/workflows/ci.yml`.

- [ ] **Step 1: API e collector.** Criar `ci.yml` com `permissions: contents: read` e o job `testes` em `ubuntu-latest`: `actions/checkout@v5`; `actions/setup-java@v4` (`distribution: temurin`, `java-version: 17`, `cache: maven`); `chmod +x mvnw && ./mvnw -B test`.
- [ ] **Step 2: Frontend.** Criar `ci.yml` com o job `testes`: `actions/checkout@v5`; `actions/setup-node@v4` (`node-version: 22`, `cache: npm`); `npm ci`, `npm run lint`, `npm run build`. (Troca para Angular na etapa 2.)
- [ ] **Step 3: Provar que o CI enxerga falha (só na API).** Em branch descartável `ci/verificar-ci`, quebrar um assert de um teste existente, abrir PR de teste. Esperado: `testes` vermelho com a falha do assert. Desfazer, push. Esperado: verde. Fechar o PR sem merge e apagar a branch.
- [ ] **Step 4: Verificar o collector no Linux.** Abrir o PR real. Esperado: `testes` verde. Se `InternoControllerTest` falhar também no CI, parar e avisar o Diego (é bug real, não ambiente).
- [ ] **Step 5: Commit** `ci: roda testes em PR` em cada repo, com a conferência de identidade da Task 1 Step 6.

### Task 3: Checagens de PR e de push direto

**Files:**
- Create: `.github/workflows/pr-checks.yml` (idêntico nos três repos; criar na API e copiar)

**Interfaces:**
- Produces: jobs `titulo`, `branch-atualizada` (só `pull_request`) e `sem-push-direto` (só `push` no `main`).

- [ ] **Step 1: Criar `pr-checks.yml`** com `on: pull_request` (tipos `opened, edited, synchronize, reopened`) e `on: push: branches: [main]`, `permissions: contents: read, pull-requests: read`, três jobs em `ubuntu-latest`:
  - `titulo` (`if: github.event_name == 'pull_request'`): título entra por variável de ambiente (`TITULO: ${{ github.event.pull_request.title }}`, nunca interpolado dentro do script) e é conferido com `^(feat|fix|docs|ci|chore|refactor|test|perf)(\([a-z0-9-]+\))?!?: .+`; falha listando os tipos aceitos.
  - `branch-atualizada` (`if: github.event_name == 'pull_request'`): `actions/checkout@v5` com `fetch-depth: 0` e `ref: ${{ github.event.pull_request.head.sha }}`; `git fetch origin main` e `git merge-base --is-ancestor origin/main HEAD`; se falhar, mensagem "atualize sua branch: git pull --rebase origin main".
  - `sem-push-direto` (`if: github.event_name == 'push'`): `GH_TOKEN: ${{ github.token }}`; `gh api repos/${{ github.repository }}/commits/${{ github.sha }}/pulls --jq length` deve ser `>= 1`.
- [ ] **Step 2: Título ruim.** PR de teste com título `adiciona coisa`. Esperado: `titulo` vermelho. Editar para `feat(api)!: adiciona coisa`. Esperado: verde (Review Focus 1).
- [ ] **Step 3: Branch desatualizada.** Depois que outro PR entrar no `main`, o PR de teste sem atualizar deve ficar com `branch-atualizada` vermelho; após `git merge origin/main` e push, verde (Review Focus 2).
- [ ] **Step 4: Push do merge.** No `main` após um merge pelo botão do GitHub, `sem-push-direto` verde (Review Focus 3). Push direto de verdade só se o Diego quiser provar o vermelho, e é revertido por PR.
- [ ] **Step 5: Copiar** o arquivo para collector e frontend e conferir os checks no PR deles. Commit `ci: confere título do PR, branch atualizada e push direto no main`.

### Task 4: Deploy só depois do CI verde

**Files:**
- Modify: `.github/workflows/deploy.yml` nos três repos

**Interfaces:**
- Consumes: workflow `ci` da Task 2.

- [ ] **Step 1: Editar `deploy.yml`** de cada repo: adicionar o job `ci` com `uses: ./.github/workflows/ci.yml` e, em `build-e-deploy`, `needs: ci`. Manter `concurrency`, `permissions`, `env`, `runs-on` e os passos de build, push e rollout exatamente como estão.
- [ ] **Step 2: Provar o bloqueio** (Review Focus 5), na API: numa branch com teste quebrado, `gh workflow run build-e-deploy --ref <branch>`. Esperado: `ci/testes` vermelho e `build-e-deploy` "skipped", sem imagem publicada.
- [ ] **Step 3: Caminho feliz.** Depois do merge do PR (feito pelo Diego), o push no `main` roda `ci` e, só então, `build-e-deploy`, terminando com `rollout status` verde. O Diego acompanha o primeiro deploy de cada repo, pois esta é a única task que muda produção.
- [ ] **Step 4: Commit** `ci: deploy só roda depois do CI verde`.

### Task 5: Documentação viva na API

**Files:**
- Create: `gap-radar-api/docs/specs/2026-12-15-gap-radar-design.md`, `docs/plans/2026-12-15-etapa-1-travas-e-ci.md`, `docs/MAPA.md`
- Modify: `gap-radar-api/README.md`

- [ ] **Step 1: Copiar** o design e este plano para os caminhos acima.
- [ ] **Step 2: Criar `docs/MAPA.md`** com a tabela da seção 7 do design, cada linha `- [x]` (feito) ou `- [ ]` (falta), mais uma linha por etapa da seção 8 apontando para o plano. Regra no topo: todo PR de funcionalidade marca a linha que implementa.
- [ ] **Step 3: README:** não editar (evita conflito com os ajustes do Diego). O `CLAUDE.md` e o `docs/CONTRIBUTING.md` já apontam para `docs/MAPA.md`.
- [ ] **Step 4: Commit** `docs: design, mapa de funcionalidades e plano da etapa 1`.

### Task 6: Branch protection e segurança (Diego, admin)

**Files:** nenhum; configuração no GitHub de cada repo.

- [ ] **Step 1: Segurança do repo público.** Settings → Code security: ligar Secret scanning e Push protection. Settings → Actions → General: exigir aprovação para workflows de PR de colaboradores externos. Confirmar que nenhum workflow usa `pull_request_target` nem roda PR em `self-hosted`. Settings → General → Pull Requests: deixar só "Allow merge commits" ligado (sem squash e sem rebase) e **não** ligar "Automatically delete head branches": as branches ficam no histórico.
- [ ] **Step 2: Proteger o `main`** depois que as Tasks 2 e 3 estiverem no `main` (os checks precisam ter rodado uma vez): `gh api -X PUT repos/fabrodiego/<repo>/branches/main/protection --input protecao.json`, com `required_status_checks: {strict: true, contexts: ["testes","titulo","branch-atualizada"]}`, `required_pull_request_reviews.required_approving_review_count: 1`, `enforce_admins: false`, `allow_force_pushes: false`, `restrictions: null`.
- [ ] **Step 3: Verificar:** `git push origin main` direto é recusado; PR com `testes` vermelho tem o merge bloqueado; PR sem aprovação também.
- [ ] **Step 4: Branches antigas.** Ficam como estão (decisão de 2026-12-15); se um dia quiserem limpar, é uma tarefa à parte.

## Ordem e dependências

Task 1 → Task 2 → Task 3 → Task 4 (cada uma entra no `main` antes da seguinte, para as checagens valerem nos PRs seguintes). Task 5 pode andar em paralelo depois da Task 3. Task 6 é a última, dependente do Diego.
