import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { Post, Profile } from '../api'
import { clearSession, setSession } from '../api'
import ProfilePage from './ProfilePage'

function makePost(id: number, username: string, stationName: string): Post {
  return {
    id,
    username,
    stationId: 40,
    stationName,
    caption: `${stationName}的照片`,
    photoUrl: '/uploads/a.jpg',
    thumbnailUrl: '/uploads/a-thumb.jpg',
    photos: [{ photoUrl: '/uploads/a.jpg', thumbnailUrl: '/uploads/a-thumb.jpg' }],
    likeCount: 1,
    averageRating: 8,
    ratingCount: 1,
    createdAt: '2026-12-12T12:00:00Z',
  }
}

function stubProfile(profile: Profile) {
  vi.stubGlobal(
    'fetch',
    vi.fn(async () => ({ ok: true, status: 200, json: async () => profile })),
  )
}

describe('ProfilePage 個人頁', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('沒登入時提示登入，不打 API', () => {
    const onNeedLogin = vi.fn()
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    render(<ProfilePage onNeedLogin={onNeedLogin} />)
    expect(screen.getByText(/登入後可以在這裡回看/)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: '去登入／註冊' }))
    expect(onNeedLogin).toHaveBeenCalledTimes(1)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('分開顯示自己的貼文、追蹤車站與追蹤車站的最新照片（含上傳者）', async () => {
    setSession('test-token', 'matthew')
    stubProfile({
      username: 'matthew',
      myPosts: [makePost(1, 'matthew', '唭哩岸')],
      followedStations: [
        { stationId: 40, stationName: '明德', code: 'R18', line: '淡水信義線', followedAt: '2026-12-12T12:00:00Z' },
      ],
      followedStationPosts: [makePost(2, 'someone', '明德')],
    })
    render(<ProfilePage onNeedLogin={vi.fn()} />)
    await waitFor(() => expect(screen.getByText('matthew 的個人頁')).toBeInTheDocument())
    expect(screen.getByRole('heading', { name: '我上傳的貼文' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '我追蹤的車站' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '追蹤車站的最新照片' })).toBeInTheDocument()
    expect(screen.getByText('你上傳的')).toBeInTheDocument()
    expect(screen.getByText('someone')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /取消追蹤/ })).toBeInTheDocument()
  })

  it('沒有貼文也沒追蹤車站時顯示清楚的空狀態', async () => {
    setSession('test-token', 'matthew')
    stubProfile({ username: 'matthew', myPosts: [], followedStations: [], followedStationPosts: [] })
    render(<ProfilePage onNeedLogin={vi.fn()} />)
    await waitFor(() => expect(screen.getByText(/還沒有上傳過照片/)).toBeInTheDocument())
    expect(screen.getByText(/還沒有追蹤任何車站/)).toBeInTheDocument()
    expect(screen.getByText(/追蹤車站後，這裡會顯示/)).toBeInTheDocument()
  })
})

describe('ProfilePage 帳號設定', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  function stubByPath(handlers: Record<string, (init?: RequestInit) => { status: number; body: unknown }>) {
    const fetchMock = vi.fn(async (path: string, init?: RequestInit) => {
      const handler = handlers[path]
      if (!handler) throw new Error(`unexpected ${path}`)
      const { status, body } = handler(init)
      return { ok: status < 400, status, json: async () => body }
    })
    vi.stubGlobal('fetch', fetchMock)
    return fetchMock
  }

  const emptyProfile: Profile = {
    username: 'matthew',
    myPosts: [],
    followedStations: [],
    followedStationPosts: [],
  }

  it('顯示 email 與未驗證狀態，可重寄驗證信', async () => {
    setSession('test-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: false })
    stubByPath({
      '/api/me/profile': () => ({ status: 200, body: emptyProfile }),
      '/api/auth/me': () => ({
        status: 200,
        body: {
          id: 1,
          username: 'matthew',
          email: 'm@example.com',
          emailVerified: false,
          createdAt: '2026-12-13T00:00:00Z',
        },
      }),
      '/api/auth/resend-verification': () => ({ status: 200, body: { message: 'sent' } }),
    })
    render(<ProfilePage onNeedLogin={vi.fn()} />)

    await waitFor(() => expect(screen.getByRole('heading', { name: '帳號設定' })).toBeInTheDocument())
    expect(screen.getByText('m@example.com')).toBeInTheDocument()
    expect(screen.getByText('尚未驗證')).toBeInTheDocument()
    // 原三區不受影響
    expect(screen.getByRole('heading', { name: '我上傳的貼文' })).toBeInTheDocument()

    fireEvent.click(screen.getByRole('button', { name: '重寄驗證信' }))
    await waitFor(() => expect(screen.getByText(/驗證信已重寄/)).toBeInTheDocument())
  })

  it('舊帳號無 email 可綁定，成功顯示驗證信提示', async () => {
    setSession('test-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: false })
    const fetchMock = stubByPath({
      '/api/me/profile': () => ({ status: 200, body: emptyProfile }),
      '/api/auth/me': () => ({
        status: 200,
        body: { id: 1, username: 'matthew', email: null, emailVerified: false, createdAt: '2026-12-13T00:00:00Z' },
      }),
      '/api/auth/email': () => ({
        status: 200,
        body: { id: 1, username: 'matthew', email: 'm@example.com', emailVerified: false },
      }),
    })
    render(<ProfilePage onNeedLogin={vi.fn()} />)

    await waitFor(() => expect(screen.getByText('尚未綁定 email')).toBeInTheDocument())
    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'm@example.com' } })
    fireEvent.click(screen.getByRole('button', { name: '綁定 email' }))

    await waitFor(() => expect(screen.getByText(/驗證信已寄出/)).toBeInTheDocument())
    expect(screen.getByText('m@example.com')).toBeInTheDocument()
    const bindCall = (fetchMock.mock.calls as unknown as [string, RequestInit][]).find(
      ([path]) => path === '/api/auth/email',
    )!
    expect(JSON.parse(String(bindCall[1].body))).toEqual({ email: 'm@example.com' })
  })

  it('改密碼：舊密碼錯顯示錯誤，成功顯示密碼已更新', async () => {
    setSession('test-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    let changeCalls = 0
    stubByPath({
      '/api/me/profile': () => ({ status: 200, body: emptyProfile }),
      '/api/auth/me': () => ({
        status: 200,
        body: {
          id: 1,
          username: 'matthew',
          email: 'm@example.com',
          emailVerified: true,
          createdAt: '2026-12-13T00:00:00Z',
        },
      }),
      '/api/auth/change-password': () => {
        changeCalls += 1
        return changeCalls === 1
          ? { status: 401, body: { message: 'Current password incorrect' } }
          : { status: 200, body: { message: 'ok' } }
      },
    })
    render(<ProfilePage onNeedLogin={vi.fn()} />)
    await waitFor(() => expect(screen.getByText('已驗證')).toBeInTheDocument())

    fireEvent.change(screen.getByLabelText('目前密碼'), { target: { value: 'wrongpass1' } })
    fireEvent.change(screen.getByLabelText(/新密碼/), { target: { value: 'Newpass123!' } })
    fireEvent.click(screen.getByRole('button', { name: '更新密碼' }))
    await waitFor(() => expect(screen.getByText('目前密碼錯誤')).toBeInTheDocument())

    fireEvent.change(screen.getByLabelText('目前密碼'), { target: { value: 'oldpass123' } })
    fireEvent.click(screen.getByRole('button', { name: '更新密碼' }))
    await waitFor(() => expect(screen.getByText('密碼已更新')).toBeInTheDocument())
  })

  it('帳號資料載入失敗不影響原三區', async () => {
    setSession('test-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    stubByPath({
      '/api/me/profile': () => ({ status: 200, body: emptyProfile }),
      '/api/auth/me': () => ({ status: 500, body: { message: 'boom' } }),
    })
    render(<ProfilePage onNeedLogin={vi.fn()} />)

    await waitFor(() => expect(screen.getByText('帳號資料載入失敗，請稍後再試')).toBeInTheDocument())
    expect(screen.getByRole('heading', { name: '我上傳的貼文' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '我追蹤的車站' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: '追蹤車站的最新照片' })).toBeInTheDocument()
  })
})
