# Radar de Vagas

Projeto meu para coletar vagas de TI, classificar pelo meu perfil e acompanhar candidaturas. Esta é a base: coleta vagas de várias fontes (Gupy, InHire, Greenhouse, Lever, Enlizt e outras), guarda no Postgres, mostra numa tela em React e filtra só o que é **remoto ou da Grande Florianópolis**, nos níveis **estágio, júnior e pleno**.

## Como rodar

Precisa de Java 17, Node 20 e um Postgres.

```bash
# frontend (o build vai para backend/src/main/resources/static)
cd frontend && npm ci && npm run build

# backend (variáveis de ambiente DB_HOST, DB_PORT, DB_NAME, DB_USER, DB_PASSWORD)
cd ../backend && ./mvnw spring-boot:run
```

A tela abre em http://localhost:8080 e o health fica em `/actuator/health`. O schema é criado pelo Flyway. Acesso que não vem do próprio computador exige a variável `RADAR_SENHA`.

Testes: `cd backend && ./mvnw test` (usa H2 em modo PostgreSQL). Imagem: `docker build -t radar-vagas .`

## Créditos

A base original (coleta, classificação e tela) é do Rafael, que é o autor do projeto de origem. Aqui eu adaptei para Postgres e para rodar em container.
