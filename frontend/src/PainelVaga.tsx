import { MatchCandidaturas } from './MatchCandidaturas'
import { useEffect, useState } from 'react'
import {
  api,
  emCandidatura,
  emReais,
  faixaEmReais,
  type Etapa,
  type Status,
  type Vaga,
} from './api'
import { rotuloStatus } from './App'

interface Props {
  vaga: Vaga
  onMudou: (v: Vaga) => void
  /** Ao voltar do site da vaga, o Radar pergunta se você se candidatou. */
  onAbriuSite: () => void
}

const STATUS: Status[] = ['NOVA', 'PREPARADA', 'CANDIDATADO', 'TESTE', 'ENTREVISTA', 'PROPOSTA', 'RECUSADO', 'DESCARTADA', 'ENCERRADA']

const dataLonga = (iso: string) =>
  new Date(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: 'short', year: 'numeric' })

export function PainelVaga({ vaga, onMudou, onAbriuSite }: Props) {
  const [erro, setErro] = useState<string | null>(null)
  const [descricaoAberta, setDescricaoAberta] = useState(true)
  const [etapas, setEtapas] = useState<Etapa[]>([])

  useEffect(() => {
    api
      .detalhe(vaga.id)
      .then((d) => {
        setEtapas(d.etapas ?? [])
      })
      .catch(() => {})
  }, [vaga.id])

  async function mudarStatus(s: Status) {
    try {
      onMudou(await api.status(vaga.id, s))
      if (s !== vaga.status) setEtapas((e) => [...e, { status: s, quando: new Date().toISOString() }])
    } catch (e) {
      setErro((e as Error).message)
    }
  }

  const estudando = vaga.estudando ?? []
  const tem = vaga.obrigatorias.filter((t) => !vaga.faltando.includes(t) && !estudando.includes(t))
  const local =
    vaga.modelo === 'remoto'
      ? 'Remoto'
      : vaga.modelo === 'exterior'
        ? 'Remoto no exterior (vaga gringa, quase sempre em inglês)'
        : `${vaga.modelo === 'hibrido' ? 'Híbrido' : 'Presencial'} em ${vaga.cidade}`

  return (
    <article className="painel">
      <header className="painel-cabeca">
        <h2>{vaga.titulo}</h2>
        <p className="painel-meta">
          {vaga.empresa || 'Empresa não informada'}, {local}
          {vaga.publicadaEm && <>, publicada em {new Date(vaga.publicadaEm).toLocaleDateString('pt-BR')}</>}
        </p>
        <div className="painel-acoes">
          <a className="btn secundario" href={vaga.url.startsWith('http') ? vaga.url : undefined} target="_blank" rel="noreferrer" onClick={onAbriuSite}>
            Abrir vaga no site
          </a>
          {!emCandidatura(vaga.status) && (
            <button className="btn candidatei" onClick={() => mudarStatus('CANDIDATADO')}>
              ✓ Candidatei
            </button>
          )}
          <label className="status">
            Situação{' '}
            <select value={vaga.status} onChange={(e) => mudarStatus(e.target.value as Status)}>
              {STATUS.map((s) => (
                <option key={s} value={s}>
                  {rotuloStatus(s)}
                </option>
              ))}
            </select>
          </label>
        </div>
        {erro && (
          <p className="erro" role="alert">
            {erro}
          </p>
        )}
      </header>

      {vaga.tambemEm.length > 0 && (
        <p className="tambem-em">
          Também apareceu em:{' '}
          {vaga.tambemEm.map((o, i) => (
            <span key={o.url}>
              {i > 0 && ', '}
              <a href={o.url} target="_blank" rel="noreferrer" onClick={onAbriuSite}>
                {o.fonte}
              </a>
            </span>
          ))}
        </p>
      )}

      {(emCandidatura(vaga.status) || etapas.some((e) => emCandidatura(e.status))) && (
        <section className="andamento">
          <h3>Andamento da candidatura</h3>
          {etapas.length === 0 ? (
            <p className="nota">
              Você marcou esta vaga antes de o Radar guardar datas. Daqui para frente, cada mudança de situação fica
              registrada aqui.
            </p>
          ) : (
            <ol className="linha-tempo">
              {etapas.map((e, i) => (
                <li key={i} className={`etapa etapa-${e.status.toLowerCase()}`}>
                  <strong>{rotuloStatus(e.status)}</strong> <span className="nota">{dataLonga(e.quando)}</span>
                </li>
              ))}
            </ol>
          )}
          {vaga.status === 'CANDIDATADO' && (
            <p className="nota">
              Quando a empresa responder, mude a situação acima para Teste técnico, Entrevista, Proposta ou Recusado.
            </p>
          )}
        </section>
      )}

      <MatchCandidaturas vaga={vaga} onMudou={onMudou} />

      <section className="techs">
        <h3>O que a vaga pede</h3>
        <ul className="chips">
          {tem.map((t) => (
            <li key={t} className="chip tem">
              {t}
            </li>
          ))}
          {estudando.map((t) => (
            <li key={t} className="chip estudo" title="Você está estudando">
              {t} (estudando)
            </li>
          ))}
          {vaga.faltando.map((t) => (
            <li key={t} className="chip falta" title="Não está no seu perfil">
              {t}
            </li>
          ))}
          {vaga.obrigatorias.length === 0 && <li className="nota">Não achei tecnologias na descrição.</li>}
        </ul>
        {vaga.desejaveis.length > 0 && (
          <p className="desejaveis">Diferenciais: {vaga.desejaveis.join(', ')}</p>
        )}
      </section>

      <section className="salario">
        <h3>Salário</h3>
        <p className="salario-faixa">
          {faixaEmReais(vaga.salario)}
          <span className="nota"> por mês, {vaga.salario.informado ? 'informado na vaga' : `estimativa para ${vaga.salario.nivel.toLowerCase()}`}{vaga.salario.pj ? ', PJ' : ''}</span>
        </p>
        <p>
          Pretensão sugerida: <strong>{emReais(vaga.salario.sugestao)}</strong>
        </p>
        <p className="nota">{vaga.salario.explicacao}</p>
      </section>

      <section className="descricao">
        <button className="link" onClick={() => setDescricaoAberta(!descricaoAberta)} aria-expanded={descricaoAberta}>
          {descricaoAberta ? 'Esconder descrição da vaga' : 'Ver descrição da vaga'}
        </button>
        {descricaoAberta && <pre className="descricao-texto">{vaga.descricao}</pre>}
      </section>
    </article>
  )
}
