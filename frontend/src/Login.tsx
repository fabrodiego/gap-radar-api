import { useState } from 'react'
import { api } from './api'

export function Login({ onEntrou }: { onEntrou: () => void }) {
  const [senha, setSenha] = useState('')
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  async function entrar(e: React.FormEvent) {
    e.preventDefault()
    setEnviando(true)
    setErro(null)
    try {
      await api.login(senha)
      onEntrou()
    } catch (err) {
      const m = (err as Error).message
      setErro(m.includes('429') ? 'Muitas tentativas. Aguarde 10 min.' : m.includes('401') ? 'Senha incorreta.' : m)
      setSenha('')
    } finally {
      setEnviando(false)
    }
  }

  return (
    <main className="login">
      <form className="login-card" onSubmit={entrar}>
        <svg viewBox="0 0 32 32" aria-hidden="true" className="login-logo">
          <circle cx="16" cy="16" r="14" />
          <circle cx="16" cy="16" r="9" className="anel" />
          <circle cx="16" cy="16" r="3" className="centro" />
        </svg>
        <h1>Radar de Vagas</h1>
        <label htmlFor="senha">Senha</label>
        <input
          id="senha"
          type="password"
          autoComplete="current-password"
          autoFocus
          value={senha}
          onChange={(e) => setSenha(e.target.value)}
        />
        {erro && (
          <p className="perfil-erro" role="alert">
            {erro}
          </p>
        )}
        <button className="btn primario" type="submit" disabled={enviando || senha === ''}>
          {enviando ? 'Entrando…' : 'Entrar'}
        </button>
      </form>
    </main>
  )
}
