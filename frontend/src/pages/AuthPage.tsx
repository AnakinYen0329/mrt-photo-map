import { useEffect, useRef, useState } from 'react'
import {
  ApiError,
  forgotPassword,
  isLoggedIn,
  login,
  register,
  resendVerification,
  resetPassword,
  verifyEmail,
} from '../api'
import PasswordField from '../components/PasswordField'

interface Props {
  onDone: () => void
  /** 驗證信連結帶的 token（/?verifyToken=XXX）：進頁面直接驗證。 */
  initialVerifyToken?: string | null
  /** 重設信連結帶的 token（/?resetToken=XXX）：進頁面直接進重設模式。 */
  initialResetToken?: string | null
}

type Mode = 'login' | 'register' | 'forgot' | 'reset'
type VerifyState = 'verifying' | 'success' | 'failed' | null

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/

const TITLES: Record<Mode, string> = {
  login: '登入',
  register: '註冊',
  forgot: '忘記密碼',
  reset: '重設密碼',
}

/**
 * 帳號頁：登入（帳號或 email）/ 註冊（帳號 + email + 密碼）/ 忘記密碼 / 重設密碼，
 * 以及驗證信連結的處理。註冊成功自動登入，未驗證 email 時先顯示驗證提示再進站。
 */
export default function AuthPage({ onDone, initialVerifyToken, initialResetToken }: Props) {
  const [mode, setMode] = useState<Mode>(initialResetToken ? 'reset' : 'login')
  const [username, setUsername] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [touched, setTouched] = useState({ username: false, email: false, password: false })
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [done, setDone] = useState('')
  // 註冊成功但 email 未驗證：顯示驗證提示畫面（已自動登入，可先進站）
  const [pendingVerifyEmail, setPendingVerifyEmail] = useState<string | null>(null)
  const [resendMessage, setResendMessage] = useState('')
  const [verifyState, setVerifyState] = useState<VerifyState>(initialVerifyToken ? 'verifying' : null)
  const verifyStarted = useRef(false)

  useEffect(() => {
    if (!initialVerifyToken || verifyStarted.current) return
    verifyStarted.current = true
    verifyEmail(initialVerifyToken)
      .then(() => setVerifyState('success'))
      .catch(() => setVerifyState('failed'))
  }, [initialVerifyToken])

  function switchMode(next: Mode) {
    setMode(next)
    setError('')
    setDone('')
    setTouched({ username: false, email: false, password: false })
  }

  // ---- 即時欄位驗證（blur 或送出後顯示） ----
  const usernameError =
    mode === 'register'
      ? username.trim().length < 3 || username.trim().length > 30
        ? '帳號需為 3–30 個字元'
        : ''
      : mode === 'login' && !username.trim()
        ? '請輸入帳號或 email'
        : ''
  const emailError =
    (mode === 'register' || mode === 'forgot') && !EMAIL_PATTERN.test(email.trim())
      ? '請輸入正確的 email 格式'
      : ''
  const passwordError =
    mode !== 'forgot' && password.length < 8 ? '密碼至少 8 個字元' : ''

  async function handleResend() {
    setResendMessage('')
    try {
      await resendVerification()
      setResendMessage('驗證信已重寄，請去信箱查看（沒收到請看垃圾信件匣）')
    } catch (err) {
      if (err instanceof ApiError && err.status === 429) setResendMessage('重寄太頻繁，請稍後再試')
      else setResendMessage(err instanceof ApiError ? err.message : '重寄失敗，請再試一次')
    }
  }

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault()
    setTouched({ username: true, email: true, password: true })
    if (usernameError || emailError || passwordError) return
    setBusy(true)
    setError('')
    setDone('')
    try {
      if (mode === 'register') {
        const registered = await register(username.trim(), email.trim(), password)
        // 註冊成功自動登入；寄信未設定時 emailVerified=true，直接進站
        try {
          const session = await login(username.trim(), password)
          if (registered.emailVerified || session.emailVerified) {
            onDone()
          } else {
            setPendingVerifyEmail(session.email ?? email.trim())
          }
        } catch {
          switchMode('login')
          setDone('註冊成功，請再登入一次')
        }
      } else if (mode === 'login') {
        await login(username.trim(), password)
        onDone()
      } else if (mode === 'forgot') {
        await forgotPassword(email.trim())
        setDone('如果這個 email 有註冊帳號，重設密碼信已寄出，請去信箱查看（也看看垃圾信件匣）')
      } else if (mode === 'reset') {
        if (!initialResetToken) {
          setError('重設連結已失效，請重新申請忘記密碼')
          return
        }
        await resetPassword(initialResetToken, password)
        setPassword('')
        switchMode('login')
        setDone('密碼已重設，請用新密碼登入')
      }
    } catch (err) {
      if (err instanceof ApiError && err.status === 409) {
        setError('這個帳號或 email 已經有人用了，換一個試試')
      } else if (err instanceof ApiError && err.status === 401 && mode === 'login') {
        setError('帳號或密碼錯誤')
      } else {
        setError(err instanceof ApiError ? err.message : '失敗，請再試一次')
      }
    } finally {
      setBusy(false)
    }
  }

  // ---- 驗證信連結畫面 ----
  if (verifyState) {
    return (
      <section className="auth-form auth-panel">
        <h2>Email 驗證</h2>
        {verifyState === 'verifying' && <p>驗證中…</p>}
        {verifyState === 'success' && (
          <>
            <p className="success">Email 驗證成功，現在可以上傳、按讚、評分與追蹤車站了。</p>
            {isLoggedIn() ? (
              <button type="button" className="submit-button" onClick={onDone}>
                開始使用
              </button>
            ) : (
              <button
                type="button"
                className="submit-button"
                onClick={() => {
                  setVerifyState(null)
                  switchMode('login')
                }}
              >
                去登入
              </button>
            )}
          </>
        )}
        {verifyState === 'failed' && (
          <>
            <p className="error">驗證失敗，連結可能已過期或已被使用。</p>
            {isLoggedIn() && (
              <button type="button" className="secondary-button" onClick={handleResend}>
                重寄驗證信
              </button>
            )}
            {resendMessage && <p className="auth-note">{resendMessage}</p>}
            <button
              type="button"
              className="link-button"
              onClick={() => {
                setVerifyState(null)
                switchMode('login')
              }}
            >
              回到登入
            </button>
          </>
        )}
      </section>
    )
  }

  // ---- 註冊成功、等待驗證畫面 ----
  if (pendingVerifyEmail !== null) {
    return (
      <section className="auth-form auth-panel">
        <h2>註冊成功，請驗證你的 email</h2>
        <p>
          驗證信已寄到 <strong>{pendingVerifyEmail}</strong>，
          請去信箱點連結完成驗證；沒收到的話，請看看垃圾信件匣。
        </p>
        <p className="auth-note">驗證完成前可以先逛逛，但上傳、按讚、評分與追蹤需要先驗證 email。</p>
        <button type="button" className="secondary-button" onClick={handleResend}>
          重寄驗證信
        </button>
        {resendMessage && <p className="auth-note">{resendMessage}</p>}
        <button type="button" className="submit-button" onClick={onDone}>
          先進站逛逛
        </button>
      </section>
    )
  }

  return (
    <form className="auth-form" onSubmit={handleSubmit} noValidate>
      <h2>{TITLES[mode]}</h2>
      {mode === 'forgot' && (
        <p className="auth-note">輸入註冊用的 email，我們會寄重設密碼連結給你。</p>
      )}
      {mode === 'reset' && <p className="auth-note">設定一組新密碼（至少 8 個字元）。</p>}

      {(mode === 'login' || mode === 'register') && (
        <div className="field">
          <label htmlFor="auth-username">{mode === 'login' ? '帳號或 email' : '帳號'}</label>
          <input
            id="auth-username"
            type="text"
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            onBlur={() => setTouched((t) => ({ ...t, username: true }))}
            autoComplete="username"
            aria-invalid={touched.username && usernameError ? true : undefined}
            aria-describedby={touched.username && usernameError ? 'auth-username-error' : undefined}
          />
          {touched.username && usernameError && (
            <p className="field-error" id="auth-username-error" role="alert">
              {usernameError}
            </p>
          )}
        </div>
      )}

      {(mode === 'register' || mode === 'forgot') && (
        <div className="field">
          <label htmlFor="auth-email">Email</label>
          <input
            id="auth-email"
            type="email"
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            onBlur={() => setTouched((t) => ({ ...t, email: true }))}
            autoComplete="email"
            aria-invalid={touched.email && emailError ? true : undefined}
            aria-describedby={touched.email && emailError ? 'auth-email-error' : undefined}
          />
          {touched.email && emailError && (
            <p className="field-error" id="auth-email-error" role="alert">
              {emailError}
            </p>
          )}
        </div>
      )}

      {mode !== 'forgot' && (
        <PasswordField
          id="auth-password"
          label={mode === 'reset' ? '新密碼（至少 8 個字元）' : '密碼（至少 8 個字元）'}
          value={password}
          onChange={setPassword}
          onBlur={() => setTouched((t) => ({ ...t, password: true }))}
          error={touched.password ? passwordError : ''}
          autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
          showStrength={mode === 'register' || mode === 'reset'}
        />
      )}

      <button type="submit" disabled={busy}>
        {busy
          ? '處理中…'
          : mode === 'login'
            ? '登入'
            : mode === 'register'
              ? '註冊'
              : mode === 'forgot'
                ? '寄送重設信'
                : '重設密碼'}
      </button>

      <div className="auth-links">
        {mode === 'login' && (
          <>
            <button type="button" className="link-button" onClick={() => switchMode('register')}>
              還沒有帳號？去註冊
            </button>
            <button type="button" className="link-button" onClick={() => switchMode('forgot')}>
              忘記密碼？
            </button>
          </>
        )}
        {mode === 'register' && (
          <button type="button" className="link-button" onClick={() => switchMode('login')}>
            已有帳號？去登入
          </button>
        )}
        {(mode === 'forgot' || mode === 'reset') && (
          <button type="button" className="link-button" onClick={() => switchMode('login')}>
            回到登入
          </button>
        )}
      </div>

      {error && (
        <p className="error" role="alert">
          {error}
        </p>
      )}
      {done && <p className="success">{done}</p>}
    </form>
  )
}
