import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { clearSession, getRefreshToken, getToken, getUsername, setSession } from '../api'
import AuthPage from './AuthPage'

function fillLogin(username = 'matthew', password = 'secret123') {
  fireEvent.change(screen.getByLabelText(/帳號/), { target: { value: username } })
  fireEvent.change(screen.getByLabelText(/密碼/), { target: { value: password } })
}

function fillRegister(username = 'matthew', email = 'm@example.com', password = 'secret123') {
  fireEvent.change(screen.getByLabelText('帳號'), { target: { value: username } })
  fireEvent.change(screen.getByLabelText('Email'), { target: { value: email } })
  fireEvent.change(screen.getByLabelText(/密碼/), { target: { value: password } })
}

function jsonResponse(status: number, body: unknown) {
  return { ok: status < 400, status, json: async () => body }
}

describe('AuthPage 註冊／登入', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('註冊帶帳號+email+密碼，成功自動登入並顯示驗證信提示，可重寄再進站', async () => {
    const onDone = vi.fn()
    const fetchMock = vi.fn(async (path: string) => {
      if (path === '/api/auth/register') {
        return jsonResponse(201, { id: 1, username: 'matthew', email: 'm@example.com', emailVerified: false })
      }
      if (path === '/api/auth/login') {
        return jsonResponse(200, {
          token: 'test-token',
          refreshToken: 'refresh-1',
          username: 'matthew',
          email: 'm@example.com',
          emailVerified: false,
        })
      }
      if (path === '/api/auth/resend-verification') return jsonResponse(200, { message: 'sent' })
      throw new Error(`unexpected ${path}`)
    })
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={onDone} />)

    fireEvent.click(screen.getByRole('button', { name: '還沒有帳號？去註冊' }))
    expect(screen.getByRole('heading', { name: '註冊' })).toBeInTheDocument()
    fillRegister()
    fireEvent.click(screen.getByRole('button', { name: '註冊' }))

    await waitFor(() =>
      expect(screen.getByRole('heading', { name: '註冊成功，請驗證你的 email' })).toBeInTheDocument(),
    )
    expect(screen.getByText(/驗證信已寄到/)).toBeInTheDocument()
    expect(screen.getByText(/垃圾信件匣/)).toBeInTheDocument()
    const calls = fetchMock.mock.calls as unknown as [string, RequestInit][]
    expect(calls[0][0]).toBe('/api/auth/register')
    expect(JSON.parse(String(calls[0][1].body))).toEqual({
      username: 'matthew',
      email: 'm@example.com',
      password: 'secret123',
    })
    expect(calls[1][0]).toBe('/api/auth/login')
    expect(getToken()).toBe('test-token')
    expect(getRefreshToken()).toBe('refresh-1')
    expect(onDone).not.toHaveBeenCalled()

    fireEvent.click(screen.getByRole('button', { name: '重寄驗證信' }))
    await waitFor(() => expect(screen.getByText(/驗證信已重寄/)).toBeInTheDocument())

    fireEvent.click(screen.getByRole('button', { name: '先進站逛逛' }))
    expect(onDone).toHaveBeenCalledTimes(1)
  })

  it('註冊時 email 已驗證（寄信未設定模式）直接進站，不顯示驗證提示', async () => {
    const onDone = vi.fn()
    vi.stubGlobal(
      'fetch',
      vi.fn(async (path: string) => {
        if (path === '/api/auth/register') {
          return jsonResponse(201, { id: 1, username: 'matthew', email: 'm@example.com', emailVerified: true })
        }
        return jsonResponse(200, {
          token: 'test-token',
          refreshToken: 'refresh-1',
          username: 'matthew',
          email: 'm@example.com',
          emailVerified: true,
        })
      }),
    )
    render(<AuthPage onDone={onDone} />)
    fireEvent.click(screen.getByRole('button', { name: '還沒有帳號？去註冊' }))
    fillRegister()
    fireEvent.click(screen.getByRole('button', { name: '註冊' }))

    await waitFor(() => expect(onDone).toHaveBeenCalledTimes(1))
    expect(screen.queryByText(/請驗證你的 email/)).not.toBeInTheDocument()
  })

  it('註冊帳號或 email 重複（409）顯示換一個的錯誤', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => jsonResponse(409, { message: 'Username or email already taken' })),
    )
    render(<AuthPage onDone={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: '還沒有帳號？去註冊' }))
    fillRegister()
    fireEvent.click(screen.getByRole('button', { name: '註冊' }))

    await waitFor(() =>
      expect(screen.getByText('這個帳號或 email 已經有人用了，換一個試試')).toBeInTheDocument(),
    )
  })

  it('註冊即時欄位錯誤：帳號太短、email 格式錯時擋下不打 API', () => {
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: '還沒有帳號？去註冊' }))
    fillRegister('ab', 'not-an-email', 'secret123')
    fireEvent.click(screen.getByRole('button', { name: '註冊' }))

    expect(screen.getByText('帳號需為 3–30 個字元')).toBeInTheDocument()
    expect(screen.getByText('請輸入正確的 email 格式')).toBeInTheDocument()
    expect(screen.getByLabelText('Email')).toHaveAttribute('aria-invalid', 'true')
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('註冊顯示密碼強度，密碼可顯示/隱藏切換', () => {
    vi.stubGlobal('fetch', vi.fn())
    render(<AuthPage onDone={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: '還沒有帳號？去註冊' }))

    const passwordInput = screen.getByLabelText(/密碼/)
    fireEvent.change(passwordInput, { target: { value: 'abcdefgh' } })
    expect(screen.getByText('密碼強度：弱')).toBeInTheDocument()
    fireEvent.change(passwordInput, { target: { value: 'Abcdef123!xy' } })
    expect(screen.getByText('密碼強度：強')).toBeInTheDocument()

    expect(passwordInput).toHaveAttribute('type', 'password')
    fireEvent.click(screen.getByRole('button', { name: '顯示' }))
    expect(passwordInput).toHaveAttribute('type', 'text')
    fireEvent.click(screen.getByRole('button', { name: '隱藏' }))
    expect(passwordInput).toHaveAttribute('type', 'password')
  })

  it('登入成功存 JWT/refresh token 與帳號，並呼叫 onDone（可用 email 登入）', async () => {
    const onDone = vi.fn()
    vi.stubGlobal(
      'fetch',
      vi.fn(async () =>
        jsonResponse(200, {
          token: 'test-token',
          refreshToken: 'refresh-1',
          username: 'matthew',
          email: 'm@example.com',
          emailVerified: true,
        }),
      ),
    )
    render(<AuthPage onDone={onDone} />)
    fillLogin('m@example.com')
    fireEvent.click(screen.getByRole('button', { name: '登入' }))

    await waitFor(() => expect(onDone).toHaveBeenCalledTimes(1))
    expect(getToken()).toBe('test-token')
    expect(getRefreshToken()).toBe('refresh-1')
    expect(getUsername()).toBe('matthew')
  })

  it('登入帳密錯誤（401）顯示錯誤，不存 token', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => jsonResponse(401, { message: 'Invalid username or password' })),
    )
    render(<AuthPage onDone={vi.fn()} />)
    fillLogin('matthew', 'wrongpass')
    fireEvent.click(screen.getByRole('button', { name: '登入' }))

    await waitFor(() => expect(screen.getByText('帳號或密碼錯誤')).toBeInTheDocument())
    expect(getToken()).toBeNull()
  })

  it('密碼少於 8 個字元時擋下，不打 API', () => {
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={vi.fn()} />)
    fillLogin('matthew', '123')
    fireEvent.click(screen.getByRole('button', { name: '登入' }))

    expect(screen.getByText('密碼至少 8 個字元')).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('忘記密碼模式寄重設信，顯示 generic 提示', async () => {
    const fetchMock = vi.fn(async () => jsonResponse(200, { message: 'ok' }))
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={vi.fn()} />)

    fireEvent.click(screen.getByRole('button', { name: '忘記密碼？' }))
    expect(screen.getByRole('heading', { name: '忘記密碼' })).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'm@example.com' } })
    fireEvent.click(screen.getByRole('button', { name: '寄送重設信' }))

    await waitFor(() => expect(screen.getByText(/重設密碼信已寄出/)).toBeInTheDocument())
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/auth/forgot-password')
    expect(JSON.parse(String(init.body))).toEqual({ email: 'm@example.com' })
  })

  it('重設連結（initialResetToken）進重設模式，成功後回登入', async () => {
    const fetchMock = vi.fn(async () => jsonResponse(200, { message: 'ok' }))
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={vi.fn()} initialResetToken="reset-token-1" />)

    expect(screen.getByRole('heading', { name: '重設密碼' })).toBeInTheDocument()
    fireEvent.change(screen.getByLabelText(/密碼/), { target: { value: 'Newpass123!' } })
    expect(screen.getByText(/密碼強度：/)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: '重設密碼' }))

    await waitFor(() => expect(screen.getByText('密碼已重設，請用新密碼登入')).toBeInTheDocument())
    expect(screen.getByRole('heading', { name: '登入' })).toBeInTheDocument()
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/auth/reset-password')
    expect(JSON.parse(String(init.body))).toEqual({ token: 'reset-token-1', newPassword: 'Newpass123!' })
  })

  it('驗證連結（initialVerifyToken）驗證成功後提示登入', async () => {
    const fetchMock = vi.fn(async () =>
      jsonResponse(200, { username: 'matthew', emailVerified: true }),
    )
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={vi.fn()} initialVerifyToken="verify-token-1" />)

    expect(screen.getByText('驗證中…')).toBeInTheDocument()
    await waitFor(() => expect(screen.getByText(/Email 驗證成功/)).toBeInTheDocument())
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/auth/verify-email')
    expect(JSON.parse(String(init.body))).toEqual({ token: 'verify-token-1' })

    fireEvent.click(screen.getByRole('button', { name: '去登入' }))
    expect(screen.getByRole('heading', { name: '登入' })).toBeInTheDocument()
  })

  it('已登入時驗證成功顯示開始使用，失敗顯示過期提示', async () => {
    setSession('test-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: false })
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => jsonResponse(200, { username: 'matthew', emailVerified: true })),
    )
    const onDone = vi.fn()
    render(<AuthPage onDone={onDone} initialVerifyToken="verify-token-1" />)
    await waitFor(() => expect(screen.getByText(/Email 驗證成功/)).toBeInTheDocument())
    fireEvent.click(screen.getByRole('button', { name: '開始使用' }))
    expect(onDone).toHaveBeenCalledTimes(1)
    cleanup()

    vi.stubGlobal(
      'fetch',
      vi.fn(async () => jsonResponse(400, { message: 'Invalid token' })),
    )
    render(<AuthPage onDone={vi.fn()} initialVerifyToken="bad-token" />)
    await waitFor(() => expect(screen.getByText(/驗證失敗，連結可能已過期/)).toBeInTheDocument())
  })
})
