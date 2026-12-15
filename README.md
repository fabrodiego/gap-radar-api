# GapRadar API

> **Nosso propósito:** acompanhar de perto a evolução das stacks mais demandadas pelo mercado e nos qualificar continuamente, preparados para os desafios profissionais que a nova era da tecnologia está trazendo.

O GapRadar monitora vagas de tecnologia, compara cada uma com o perfil de quem está buscando e mostra **o gap**: o que já temos, o que falta e o que vale estudar primeiro.

Esta é a API do GapRadar: perfis (DIEGO e RAFAEL), match das vagas com as skills de cada um, candidaturas com PDF para ATS, dashboard, relatório semanal e login por cookie. A coleta de vagas não é daqui: é do **collector**, e a tela é do **front** (repos separados).

A documentação interativa (Swagger) fica em **`/docs`**.

## Segmentos

Cada vaga é classificada em um único segmento (a classificação acontece no collector):

| Segmento | O que entra |
|---|---|
| **Programação** | Quem constrói software escrevendo código: desenvolvedor e programador (back-end, front-end, full stack, mobile), engenheiro de software, analista de sistemas, arquiteto de software e tech lead. |
| **Dados** | Quem coleta, transforma, modela, analisa ou visualiza dados: analista, engenheiro, cientista e arquiteto de dados, BI e analytics, pipelines e ETL, data lake e data warehouse, visualização de dados e engenharia de ML. |
| **QA e Testes** | Quem garante a qualidade do software: QA, analista e engenheiro de testes, automação de testes e SDET. |
| **DevOps** | Quem integra desenvolvimento e operações de TI, unindo pessoas, processos e automação para construir, testar, implantar e monitorar software com agilidade, segurança e confiabilidade contínuas: DevOps, SRE, platform engineering, CI/CD, observabilidade e DevSecOps. |
| **Infraestrutura** | Quem projeta, sustenta e opera a base computacional: analista e arquiteto de infraestrutura, arquiteto de integrações, NOC, redes, administração de sistemas, cloud, suporte técnico e DBA. |
| **Outros** | Vagas que não se encaixam nos segmentos acima. |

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

## Autores

Projeto desenvolvido em conjunto por **[Diego Fabro](https://github.com/fabrodiego)** e **[Rafael Gutubir](https://github.com/gutubir)**.

A base original — a coleta de vagas, a classificação por perfil e a própria ideia do radar — foi criada pelo **[Rafael Gutubir](https://github.com/gutubir)**. A partir dela, evoluímos juntos o projeto para o GapRadar: separamos em API, collector e front, adicionamos os perfis e o match de cada um, as candidaturas com PDF para ATS e o dashboard, e passamos a rodar tudo em containers.
