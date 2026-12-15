import { useEffect, useState } from 'react'
import { api, NOTA_MATCH, type Candidatura, type MatchDetalhe, type Vaga } from './api'

const PESSOAS = ['DIEGO', 'RAFAEL'] as const
const nome = (p: string) => (p === 'DIEGO' ? 'Diego' : 'Rafael')

function frase(m: MatchDetalhe[]) {
  const ok = m.filter((x) => x.nota >= NOTA_MATCH)
  if (ok.length !== 1 || m.length < 2) return null
  const fora = m.find((x) => x.pessoa !== ok[0].pessoa)!
  return `${nome(ok[0].pessoa)} dá match, ${nome(fora.pessoa)} não${
    fora.faltam.length ? `: faltam ${fora.faltam.join(', ')}. Estudar e praticar.` : '.'
  }`
}

export function MatchCandidaturas({ vaga, onMudou }: { vaga: Vaga; onMudou: (v: Vaga) => void }) {
  const [match, setMatch] = useState<MatchDetalhe[] | null>(null)
  const [cands, setCands] = useState<Candidatura[]>([])
  const [erro, setErro] = useState<string | null>(null)
  const [ocupado, setOcupado] = useState<string | null>(null)

  useEffect(() => {
    api.matchVaga(vaga.id).then(setMatch).catch(() => setMatch([]))
    api.candidaturas(vaga.id).then(setCands).catch(() => setCands([]))
  }, [vaga.id])

  async function agir(p: string, acao: 'iniciar' | 'concluir') {
    setOcupado(p + acao)
    setErro(null)
    try {
      const c = await (acao === 'iniciar' ? api.iniciarCandidatura : api.concluirCandidatura)(vaga.id, p)
      const novas = [...cands.filter((x) => x.pessoa !== c.pessoa), c]
      setCands(novas)
      onMudou({ ...vaga, candidaturas: novas.map((x) => ({ pessoa: x.pessoa, status: x.status })) })
    } catch (e) {
      setErro((e as Error).message)
    } finally {
      setOcupado(null)
    }
  }

  if (match === null) return <p className="nota">Carregando match…</p>
  const explica = frase(match)

  return (
    <section className="match-bloco" aria-label="Match e candidaturas">
      <h3>Match</h3>
      {explica && <p className="match-frase">{explica}</p>}
      {erro && (
        <p className="perfil-erro" role="alert">
          {erro}
        </p>
      )}
      <div className="match-colunas">
        {PESSOAS.map((p) => {
          const m = match.find((x) => x.pessoa === p)
          const c = cands.find((x) => x.pessoa === p)
          return (
            <div key={p} className="match-col">
              <h4>
                {nome(p)} {m && <span className={`chip ${m.nota >= NOTA_MATCH ? 'chip-match' : ''}`}>{m.nota}</span>}
              </h4>
              {m ? (
                <>
                  <ul className="linha-chips" aria-label="Atende">
                    {m.atende.map((t) => (
                      <li key={t} className="chip tem">
                        {t}
                      </li>
                    ))}
                  </ul>
                  <ul className="linha-chips" aria-label="Faltam">
                    {m.faltam.map((t) => (
                      <li key={t} className="chip falta">
                        {t}
                      </li>
                    ))}
                  </ul>
                </>
              ) : (
                <p className="nota">Sem match calculado.</p>
              )}
              <p className="nota">
                {c ? (c.status === 'CONCLUIDA' ? 'Candidatura concluída' : 'Candidatura iniciada') : 'Não candidatou'}
              </p>
            </div>
          )
        })}
      </div>
      <div className="barra-acoes" role="group" aria-label="Ações da candidatura">
        {PESSOAS.map((p) => {
          const c = cands.find((x) => x.pessoa === p)
          return (
            <div key={p} className="barra-pessoa">
              <span className="barra-nome">{nome(p)}</span>
              {!c && (
                <button className="btn secundario" disabled={ocupado !== null} onClick={() => agir(p, 'iniciar')}>
                  {ocupado === p + 'iniciar' ? 'Gerando PDF…' : 'Iniciar'}
                </button>
              )}
              {c && (
                <a className="btn secundario" href={`/api/vagas/${vaga.id}/candidaturas/${p}/pdf`} target="_blank" rel="noreferrer">
                  PDF ATS
                </a>
              )}
              {c?.status === 'INICIADA' && (
                <button className="btn primario" disabled={ocupado !== null} onClick={() => agir(p, 'concluir')}>
                  Concluir
                </button>
              )}
              {c?.status === 'CONCLUIDA' && <span className="barra-ok">Concluída</span>}
            </div>
          )
        })}
      </div>
    </section>
  )
}
