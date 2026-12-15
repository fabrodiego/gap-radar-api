import { useEffect, useState } from 'react'
import { api, type Dashboard } from './api'

const PERIODOS = [7, 30, 90]
const ROTULO_SEG: Record<string, string> = {
  DEV: 'Dev',
  DADOS: 'Dados',
  QA: 'QA',
  ANALISTA_SISTEMAS: 'Analista de Sistemas',
  DEVOPS: 'DevOps',
  INFRA: 'Infra',
  OUTRO: 'Outros',
}
const PESSOAS = ['DIEGO', 'RAFAEL'] as const
const nome = (p: string) => (p === 'DIEGO' ? 'Diego' : 'Rafael')

function Barras({ itens, cor }: { itens: { rotulo: string; valor: number }[]; cor: string }) {
  const max = Math.max(1, ...itens.map((i) => i.valor))
  return (
    <ul className="dash-barras">
      {itens.map((i) => (
        <li key={i.rotulo}>
          <span className="dash-rot">{i.rotulo}</span>
          <span className="dash-trilho" aria-hidden="true">
            <span style={{ width: `${(i.valor / max) * 100}%`, background: cor }} />
          </span>
          <span className="dash-val">{i.valor}</span>
        </li>
      ))}
    </ul>
  )
}

function Dias({ dados }: { dados: { dia: string; total: number }[] }) {
  const max = Math.max(1, ...dados.map((d) => d.total))
  const w = 100 / Math.max(1, dados.length)
  const fmt = (d: string) => new Date(d + 'T12:00:00').toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit' })
  return (
    <figure className="dash-dias">
      <svg viewBox="0 0 100 40" preserveAspectRatio="none" role="img" aria-label={`Vagas novas por dia, máximo ${max}`}>
        {dados.map((d, i) => (
          <rect key={d.dia} x={i * w + w * 0.1} y={40 - (d.total / max) * 38} width={w * 0.8} height={(d.total / max) * 38} fill="#818cf8">
            <title>{`${fmt(d.dia)}: ${d.total}`}</title>
          </rect>
        ))}
      </svg>
      {dados.length > 0 && (
        <figcaption>
          <span>{fmt(dados[0].dia)}</span>
          <span>pico: {max}</span>
          <span>{fmt(dados[dados.length - 1].dia)}</span>
        </figcaption>
      )}
    </figure>
  )
}

export function DashboardTela() {
  const [dias, setDias] = useState(30)
  const [d, setD] = useState<Dashboard | null>(null)
  const [erro, setErro] = useState<string | null>(null)

  useEffect(() => {
    setD(null)
    setErro(null)
    api.dashboard(dias).then(setD).catch((e: Error) => setErro(e.message))
  }, [dias])

  const total = d?.vagasPorSegmento.reduce((a, b) => a + b.total, 0) ?? 0
  const cand = (p: 'DIEGO' | 'RAFAEL') => (d ? d.candidaturas[p].iniciadas + d.candidaturas[p].concluidas : 0)

  return (
    <main className="dash">
      <header className="dash-topo">
        <h1>Dashboard</h1>
        <div className="atalhos" role="group" aria-label="Período">
          {PERIODOS.map((p) => (
            <button key={p} className={`atalho ${dias === p ? 'ligado' : ''}`} aria-pressed={dias === p} onClick={() => setDias(p)}>
              {p} dias
            </button>
          ))}
        </div>
      </header>
      {erro && (
        <p className="perfil-erro" role="alert">
          {erro}
        </p>
      )}
      {!d && !erro && <p className="nota">Carregando…</p>}
      {d && (
        <>
          <ul className="dash-kpis">
            {[
              ['Vagas no período', total],
              ['Match Diego', d.match.DIEGO + d.match.AMBOS],
              ['Match Rafael', d.match.RAFAEL + d.match.AMBOS],
              ['Match dos dois', d.match.AMBOS],
              ['Candidaturas', cand('DIEGO') + cand('RAFAEL')],
            ].map(([r, v]) => (
              <li key={r}>
                <strong>{v}</strong>
                <span>{r}</span>
              </li>
            ))}
          </ul>

          <section className="dash-gaps" aria-label="O que mais falta">
            <h2>O que mais falta</h2>
            <p className="nota">Skills que aparecem nas vagas recentes e ainda não estão no perfil. Comece pelas do topo.</p>
            <div className="dash-gaps-grade">
              {PESSOAS.map((p) => (
                <div key={p} className="dash-card">
                  <h3>{nome(p)}</h3>
                  {d.topGaps[p].length === 0 ? (
                    <p className="nota">Nenhuma skill faltando.</p>
                  ) : (
                    <Barras
                      cor="#fbbf24"
                      itens={d.topGaps[p].slice(0, 10).map((g) => ({ rotulo: g.skill, valor: g.vagas }))}
                    />
                  )}
                  <p className="nota">
                    Candidaturas: {d.candidaturas[p].iniciadas} iniciadas, {d.candidaturas[p].concluidas} concluídas
                  </p>
                </div>
              ))}
            </div>
          </section>

          <div className="dash-grade">
            <section className="dash-card">
              <h2>Vagas por segmento</h2>
              <Barras
                cor="#818cf8"
                itens={d.vagasPorSegmento.map((s) => ({ rotulo: ROTULO_SEG[s.segmento] ?? s.segmento, valor: s.total }))}
              />
            </section>
            <section className="dash-card">
              <h2>Vagas novas por dia</h2>
              <Dias dados={d.novasPorDia} />
            </section>
          </div>
        </>
      )}
    </main>
  )
}
