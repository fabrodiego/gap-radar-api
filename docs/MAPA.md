# Mapa de funcionalidades

Regra: todo PR de funcionalidade marca aqui a linha que implementa. `[x]` = feito, `[ ]` = falta.

## Funcionalidades

- [x] Coleta (Gupy, InHire, Greenhouse, Lever, Enlizt, Programathor, Remotar, Trampos, GitHub, JSearch) — destino: collector
- [x] Importar vaga colada, fechar encerradas, classificar, segmentos — destino: collector (API repassa)
- [x] Salário estimado, skills da vaga, relatório semanal, links de busca — destino: api
- [x] Perfis por pessoa, match, candidatura por pessoa, dashboard — destino: api
- [x] Login, app no iPhone, Swagger, deploy em containers — destino: api + frontend
- [x] Currículo PDF ATS genérico — destino: api
- [x] Telas atuais em Angular — destino: frontend (etapa 2)
- [ ] Currículo PDF adaptado à vaga (layout próprio, reordena habilidades e projetos, projeto mais próximo) — destino: api (etapa 5)
- [x] Leitor do PDF de carreira → experiências e projetos — destino: api (etapa 4, novo)
- [x] Cliente Claude e checagem de verdade — destino: api (etapa 4)
- [ ] Respostas prontas e pergunta colada — destino: api + frontend (etapa 5)
- [ ] Rascunho de e-mail, cola de entrevista, 3 habilidades da Gupy — destino: api + frontend (etapa 5)
- [ ] Bot do Telegram, lembretes, avisos Telegram/Discord — destino: api (etapa 6)
- [ ] Grupos do Telegram como fonte (Python/Telethon) — destino: collector (etapa 7)
- [x] Notificação do Windows, túnel Cloudflare, abrir pasta — destino: descartado
- [x] Salvar PDF em pasta — destino: vira "baixar PDF"

## Etapas

- [x] 1. Travas e CI nos três repos — plano: `docs/plans/2026-12-15-etapa-1-travas-e-ci.md`
- [x] 2. Frontend em Angular (no ar desde 2026-12-20; React removido)
- [ ] 3. Migrar os dados do Rafael para o Postgres — plano a escrever
- [ ] 4. Base de IA e carreira — código pronto; falta a chave da Anthropic no Secret e guardar a carreira (bloco 0 da etapa 5)
- [ ] 5. Preparar e painel da vaga — plano: `docs/plans/2026-12-21-etapa-5-preparar.md`
- [ ] 6. Avisos (Telegram e Discord) — plano a escrever
- [ ] 7. Grupos do Telegram no collector — plano a escrever

Divisão por pessoa: `docs/ROTEIRO.md`. Design completo: `docs/specs/2026-12-15-gap-radar-design.md`.
