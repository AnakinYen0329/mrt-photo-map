import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { clearSession, getToken, getUsername } from '../api'
import AuthPage from './AuthPage'

function fillCredentials(username = 'matthew', password = 'secret123') {
  fireEvent.change(screen.getByLabelText(/帳號/), { target: { value: username } })
  fireEvent.change(screen.getByLabelText(/密碼/), { target: { value: password } })
}

describe('AuthPage 註冊／登入', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('切到註冊模式送出後打 POST /api/auth/register，成功提示再登入', async () => {
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 201,
      json: async () => ({ id: 1, username: 'matthew' }),
    }))
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={vi.fn()} />)

    fireEvent.click(screen.getByRole('button', { name: '還沒有帳號？去註冊' }))
    expect(screen.getByRole('heading', { name: '註冊' })).toBeInTheDocument()
    fillCredentials()
    fireEvent.click(screen.getByRole('button', { name: '註冊' }))

    await waitFor(() => expect(screen.getByText('註冊成功，請再登入一次')).toBeInTheDocument())
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/auth/register')
    expect(init.method).toBe('POST')
    expect(JSON.parse(String(init.body))).toEqual({ username: 'matthew', password: 'secret123' })
    // 註冊成功後切回登入模式，還沒登入（沒有 token）
    expect(screen.getByRole('heading', { name: '登入' })).toBeInTheDocument()
    expect(getToken()).toBeNull()
  })

  it('註冊帳號重複（409）顯示換一個帳號的錯誤', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: false,
        status: 409,
        json: async () => ({ message: 'Username already taken: matthew' }),
      })),
    )
    render(<AuthPage onDone={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: '還沒有帳號？去註冊' }))
    fillCredentials()
    fireEvent.click(screen.getByRole('button', { name: '註冊' }))

    await waitFor(() =>
      expect(screen.getByText('這個帳號已經有人用了，換一個帳號')).toBeInTheDocument(),
    )
  })

  it('登入成功存 JWT 與帳號，並呼叫 onDone', async () => {
    const onDone = vi.fn()
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: true,
        status: 200,
        json: async () => ({ token: 'test-token', username: 'matthew' }),
      })),
    )
    render(<AuthPage onDone={onDone} />)
    fillCredentials()
    fireEvent.click(screen.getByRole('button', { name: '登入' }))

    await waitFor(() => expect(onDone).toHaveBeenCalledTimes(1))
    expect(getToken()).toBe('test-token')
    expect(getUsername()).toBe('matthew')
  })

  it('登入帳密錯誤（401）顯示錯誤，不存 token', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: false,
        status: 401,
        json: async () => ({ message: 'Invalid username or password' }),
      })),
    )
    render(<AuthPage onDone={vi.fn()} />)
    fillCredentials('matthew', 'wrongpass')
    fireEvent.click(screen.getByRole('button', { name: '登入' }))

    await waitFor(() => expect(screen.getByText('帳號或密碼錯誤')).toBeInTheDocument())
    expect(getToken()).toBeNull()
  })

  it('密碼少於 8 個字元時擋下，不打 API', () => {
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    render(<AuthPage onDone={vi.fn()} />)
    fillCredentials('matthew', '123')
    fireEvent.click(screen.getByRole('button', { name: '登入' }))

    expect(screen.getByText('密碼至少 8 個字元')).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })
})
