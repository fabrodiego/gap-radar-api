# GapRadar API

API do GapRadar: perfis (DIEGO e RAFAEL), match das vagas com as skills de cada um, candidaturas com PDF para ATS, dashboard, relatório semanal e login por cookie. A coleta de vagas não é daqui: é do **collector**, e a tela é do **front** (repos separados).

## Como funciona

- Lê as vagas de `coleta.vaga` (somente leitura, schema do collector) e guarda o que é do usuário no schema `app` (migrations Flyway): situação da vaga, etapas, perfis e candidaturas.
- Faixa, salário estimado e match são calculados na leitura. O `perfil.yaml` continua como configuração do filtro de faixa.
- "Buscar agora", o status da coleta e "Colar vaga" são repassados ao collector (`COLLECTOR_URL`, header `X-Collector-Token`).

## Como rodar

Precisa de Java 17 e um Postgres com os schemas `coleta` (criado pelo collector) e `app` (criado por esta API).

```bash
# variáveis: DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD, RADAR_SENHA, COLLECTOR_URL, COLLECTOR_TOKEN
./mvnw spring-boot:run
```

O health fica em `/actuator/health`. Acesso que não vem do próprio computador exige login (`POST /api/login` com a `RADAR_SENHA`).

Testes: `./mvnw test` (H2 em modo PostgreSQL, com uma fixture do schema `coleta`). Imagem: `docker build -t gap-radar-api .`

## Créditos

A base original do projeto (coleta, classificação por perfil e a ideia do radar) é do **Rafael**, autor do projeto de origem. Aqui eu adaptei, separei em API, collector e front e passei a rodar em container.
