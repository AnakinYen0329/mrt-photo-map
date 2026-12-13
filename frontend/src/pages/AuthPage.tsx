import { useState } from 'react'
import { ApiError, login, register } from '../api'

interface Props {
  onDone: () => void
}

/** 登入／註冊頁：成功後把 JWT 存進 localStorage（api.ts 的 setSession）。 */
export default function AuthPage({ onDone }: Props) {
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [done, setDone] = useState('')

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    if (password.length < 8) {
      setError('密碼至少 8 個字元')
      return
    }
    setBusy(true)
    setError('')
    setDone('')
    try {
      if (mode === 'register') {
        await register(username, password)
        setDone('註冊成功，請再登入一次')
        setMode('login')
      } else {
        await login(username, password)
        onDone()
      }
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) setError('這個帳號已經有人用了，換一個帳號')
      else if (err instanceof ApiError && err.status === 401) setError('帳號或密碼錯誤')
      else setError(err instanceof ApiError ? err.message : '失敗，請再試一次')
    } finally {
      setBusy(false)
    }
  }

  return (
    <form className="auth-form" onSubmit={handleSubmit}>
      <h2>{mode === 'login' ? '登入' : '註冊'}</h2>
      <label>
        帳號
        <input type="text" value={username} onChange={(e) => setUsername(e.target.value)} required />
      </label>
      <label>
        密碼（至少 8 個字元）
        <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} required />
      </label>
      <button type="submit" disabled={busy}>
        {busy ? '處理中…' : mode === 'login' ? '登入' : '註冊'}
      </button>
      <button
        type="button"
        className="link-button"
        onClick={() => {
          setMode(mode === 'login' ? 'register' : 'login')
          setError('')
          setDone('')
        }}
      >
        {mode === 'login' ? '還沒有帳號？去註冊' : '已有帳號？去登入'}
      </button>
      {error && <p className="error">{error}</p>}
      {done && <p className="success">{done}</p>}
    </form>
  )
}
