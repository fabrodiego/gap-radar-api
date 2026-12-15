import { useEffect, useState } from 'react'
import { api, type OrigemSkill, type PerfilPessoa, type Pessoa } from './api'

const PESSOAS: Pessoa[] = ['DIEGO', 'RAFAEL']
const ORIGENS: { origem: OrigemSkill; rotulo: string }[] = [
  { origem: 'CURRICULO', rotulo: 'Currículo' },
  { origem: 'LINKEDIN_PDF', rotulo: 'PDF do LinkedIn' },
  { origem: 'GITHUB', rotulo: 'GitHub' },
]
const data = (iso?: string | null) =>
  iso ? new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' }) : 'nunca enviado'

export function Perfis() {
  return (
    <main className="perfis">
      <h1>Perfis</h1>
      <div className="perfis-grade">
        {PESSOAS.map((p) => (
          <CardPerfil key={p} pessoa={p} />
        ))}
      </div>
      <button className="link sair" onClick={() => api.logout().finally(() => window.location.reload())}>
        Sair
      </button>
    </main>
  )
}

function CardPerfil({ pessoa }: { pessoa: Pessoa }) {
  const [perfil, setPerfil] = useState<PerfilPessoa | null>(null)
  const [erro, setErro] = useState<string | null>(null)
  const [aviso, setAviso] = useState<string | null>(null)
  const [ocupado, setOcupado] = useState(false)
  const [linkedin, setLinkedin] = useState('')
  const [github, setGithub] = useState('')

  function aplicar(p: PerfilPessoa) {
    setPerfil(p)
    setLinkedin(p.linkedin ?? '')
    setGithub(p.github ?? '')
  }

  useEffect(() => {
    api.perfilPessoa(pessoa).then(aplicar).catch((e: Error) => setErro(e.message))
  }, [pessoa])

  async function rodar(acao: () => Promise<PerfilPessoa | undefined>, ok: string) {
    setOcupado(true)
    setErro(null)
    setAviso(null)
    try {
      aplicar((await acao()) ?? (await api.perfilPessoa(pessoa)))
      setAviso(ok)
    } catch (e) {
      setErro((e as Error).message)
    } finally {
      setOcupado(false)
    }
  }

  const id = pessoa.toLowerCase()
  const nome = perfil?.nome ?? (pessoa === 'DIEGO' ? 'Diego' : 'Rafael')

  return (
    <section className="card-perfil" aria-labelledby={`perfil-${id}`} aria-busy={!perfil && !erro}>
      <h2 id={`perfil-${id}`}>{nome}</h2>
      {!perfil && !erro && <p className="nota">Carregando…</p>}
      {erro && (
        <p className="perfil-erro" role="alert">
          {erro}
        </p>
      )}
      {aviso && (
        <p className="perfil-ok" role="status">
          {aviso}
        </p>
      )}
      {perfil && (
        <>
          <form
            className="perfil-form"
            onSubmit={(e) => {
              e.preventDefault()
              rodar(() => api.salvarPerfil(pessoa, { linkedin, github }), 'Perfil salvo.')
            }}
          >
            <label htmlFor={`li-${id}`}>LinkedIn</label>
            <input id={`li-${id}`} type="url" value={linkedin} onChange={(e) => setLinkedin(e.target.value)} placeholder="https://linkedin.com/in/…" />
            <label htmlFor={`gh-${id}`}>GitHub</label>
            <input id={`gh-${id}`} type="text" autoCapitalize="none" autoCorrect="off" value={github} onChange={(e) => setGithub(e.target.value)} placeholder="usuário ou link do perfil" />
            <button className="btn primario" type="submit" disabled={ocupado}>
              {ocupado ? 'Salvando…' : 'Salvar'}
            </button>
          </form>

          <div className="perfil-uploads">
            {(
              [
                ['CURRICULO', 'Currículo (PDF)', perfil.curriculoEm],
                ['LINKEDIN_PDF', 'PDF do LinkedIn', perfil.linkedinPdfEm],
              ] as const
            ).map(([tipo, rotulo, quando]) => (
              <div key={tipo}>
                <label htmlFor={`pdf-${tipo}-${id}`}>{rotulo}</label>
                <input
                  id={`pdf-${tipo}-${id}`}
                  type="file"
                  accept="application/pdf"
                  disabled={ocupado}
                  onChange={(e) => {
                    const f = e.target.files?.[0]
                    e.target.value = ''
                    if (f) rodar(() => api.enviarPdf(pessoa, tipo, f), `${rotulo} enviado.`)
                  }}
                />
                <p className="nota">Último envio: {data(quando)}</p>
              </div>
            ))}
          </div>

          <p className="nota">Atualizado em: {data(perfil.atualizadoEm)}</p>
          {ORIGENS.map(({ origem, rotulo }) => {
            const lista = perfil.skills.filter((s) => s.origem === origem)
            return (
              <div key={origem} className="perfil-skills">
                <h3>
                  {rotulo} <span className="contagem">{lista.length}</span>
                </h3>
                {lista.length === 0 ? (
                  <p className="nota">Nenhuma skill.</p>
                ) : (
                  <ul className="linha-chips">
                    {lista.map((s) => (
                      <li key={s.nome} className="chip chip-match">
                        {s.nome}
                      </li>
                    ))}
                  </ul>
                )}
              </div>
            )
          })}
        </>
      )}
    </section>
  )
}
