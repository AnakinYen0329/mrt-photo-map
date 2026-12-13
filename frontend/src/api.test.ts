import { afterEach, describe, expect, it, vi } from 'vitest'
import type { Station } from './api'
import {
  ApiError,
  changePassword,
  clearSession,
  getEmailVerified,
  getRefreshToken,
  getToken,
  groupStationsByName,
  isLoggedIn,
  login,
  logout,
  ratePost,
  register,
  resolvePhotoUrl,
  searchStations,
  setSession,
  uploadPost,
} from './api'

const stations: Station[] = [
  { id: 56, code: 'G04', line: '松山新店線', name: '大坪林', latitude: 24.9827205, longitude: 121.54134 },
  { id: 119, code: 'Y07', line: '環狀線', name: '大坪林', latitude: 24.9827205, longitude: 121.54134 },
  { id: 120, code: 'Y08', line: '環狀線', name: '十四張', latitude: 24.984333, longitude: 121.527698 },
  { id: 1, code: 'BR01', line: '文湖線', name: '動物園', latitude: 24.998205, longitude: 121.579501 },
]

describe('groupStationsByName', () => {
  it('轉乘站同名合併成一個點，保留全部 id、路線與代碼', () => {
    const groups = groupStationsByName(stations)
    expect(groups).toHaveLength(3)
    const dapinglin = groups.find((g) => g.name === '大坪林')!
    expect(dapinglin.ids).toEqual([56, 119])
    expect(dapinglin.lines).toEqual(['松山新店線', '環狀線'])
    expect(dapinglin.codes).toEqual(['G04', 'Y07'])
  })
})

describe('searchStations', () => {
  const groups = groupStationsByName(stations)

  it('用站名搜尋', () => {
    expect(searchStations(groups, '十四').map((s) => s.name)).toEqual(['十四張'])
  })

  it('用路線名搜尋，轉乘站也找得到', () => {
    expect(searchStations(groups, '環狀線').map((s) => s.name)).toEqual(['大坪林', '十四張'])
  })

  it('用代碼搜尋不分大小寫', () => {
    expect(searchStations(groups, 'y08').map((s) => s.name)).toEqual(['十四張'])
  })

  it('空白查詢回傳空陣列，查不到也是空陣列', () => {
    expect(searchStations(groups, '  ')).toEqual([])
    expect(searchStations(groups, '不存在的站')).toEqual([])
  })
})

describe('resolvePhotoUrl', () => {
  it('相對路徑與絕對網址都原樣回傳，null 回空字串', () => {
    expect(resolvePhotoUrl('/uploads/a.jpg')).toBe('/uploads/a.jpg')
    expect(resolvePhotoUrl('http://localhost:9000/mrt-photos/a.jpg')).toBe('http://localhost:9000/mrt-photos/a.jpg')
    expect(resolvePhotoUrl(null)).toBe('')
  })
})

describe('ratePost（API 封裝）', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('帶 JWT 打 POST /api/posts/{id}/rate，body 是 {score}', async () => {
    setSession('test-token', 'matthew')
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 200,
      json: async () => ({ postId: 7, username: 'matthew', score: 8, averageRating: 8.0, ratingCount: 1 }),
    }))
    vi.stubGlobal('fetch', fetchMock)

    const res = await ratePost(7, 8)

    expect(res.averageRating).toBe(8.0)
    expect(fetchMock).toHaveBeenCalledTimes(1)
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/posts/7/rate')
    expect(init.method).toBe('POST')
    expect(JSON.parse(String(init.body))).toEqual({ score: 8 })
    expect((init.headers as Record<string, string>)['Authorization']).toBe('Bearer test-token')
  })
})

describe('uploadPost（API 封裝）', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('1 張照片以 photos 欄位送出，只打一次 API', async () => {
    setSession('test-token', 'matthew')
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 201,
      json: async () => ({ id: 9, photos: [{ photoUrl: '/uploads/a.jpg' }] }),
    }))
    vi.stubGlobal('fetch', fetchMock)

    const files = [
      new File(['a'], 'a.jpg', { type: 'image/jpeg' }),
    ]
    const res = await uploadPost(120, '一張就好', files)

    expect(res.photos).toHaveLength(1)
    expect(fetchMock).toHaveBeenCalledTimes(1)
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/posts')
    const form = init.body as FormData
    expect(form.get('stationId')).toBe('120')
    expect(form.get('caption')).toBe('一張就好')
    expect(form.getAll('photos')).toHaveLength(1)
    expect(form.get('photo')).toBeNull()
  })
})

describe('帳號 API（註冊/登入 session）', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('register 帶 username/email/password', async () => {
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 201,
      json: async () => ({ id: 1, username: 'matthew', email: 'm@example.com', emailVerified: false }),
    }))
    vi.stubGlobal('fetch', fetchMock)

    const res = await register('matthew', 'm@example.com', 'secret123')

    expect(res.emailVerified).toBe(false)
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/auth/register')
    expect(JSON.parse(String(init.body))).toEqual({
      username: 'matthew',
      email: 'm@example.com',
      password: 'secret123',
    })
  })

  it('login 存 access/refresh token 與驗證旗標', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: true,
        status: 200,
        json: async () => ({
          token: 'access-1',
          refreshToken: 'refresh-1',
          username: 'matthew',
          email: 'm@example.com',
          emailVerified: false,
        }),
      })),
    )

    await login('m@example.com', 'secret123')

    expect(getToken()).toBe('access-1')
    expect(getRefreshToken()).toBe('refresh-1')
    expect(getEmailVerified()).toBe(false)
  })

  it('changePassword 帶目前的 refresh token', async () => {
    setSession('access-1', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 200,
      json: async () => ({ message: 'ok' }),
    }))
    vi.stubGlobal('fetch', fetchMock)

    await changePassword('oldpass123', 'newpass123')

    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/auth/change-password')
    expect(JSON.parse(String(init.body))).toEqual({
      currentPassword: 'oldpass123',
      newPassword: 'newpass123',
      refreshToken: 'refresh-1',
    })
  })
})

describe('access token 過期自動 refresh', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('401 時 refresh 一次（輪替）並用新 token 重試原請求', async () => {
    setSession('expired-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce({ ok: false, status: 401, json: async () => ({ message: 'expired' }) })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({
          token: 'access-2',
          refreshToken: 'refresh-2',
          username: 'matthew',
          email: 'm@example.com',
          emailVerified: true,
        }),
      })
      .mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => ({ postId: 7, username: 'matthew', score: 8, averageRating: 8, ratingCount: 1 }),
      })
    vi.stubGlobal('fetch', fetchMock)

    const res = await ratePost(7, 8)

    expect(res.averageRating).toBe(8)
    expect(fetchMock).toHaveBeenCalledTimes(3)
    const calls = fetchMock.mock.calls as unknown as [string, RequestInit][]
    expect(calls[1][0]).toBe('/api/auth/refresh')
    expect(JSON.parse(String(calls[1][1].body))).toEqual({ refreshToken: 'refresh-1' })
    expect(calls[2][0]).toBe('/api/posts/7/rate')
    expect((calls[2][1].headers as Record<string, string>)['Authorization']).toBe('Bearer access-2')
    expect(getToken()).toBe('access-2')
    expect(getRefreshToken()).toBe('refresh-2')
  })

  it('並行請求同時 401 只 refresh 一次', async () => {
    setSession('expired-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    let refreshCalls = 0
    let rateCalls = 0
    const fetchMock = vi.fn(async (path: string) => {
      if (path === '/api/auth/refresh') {
        refreshCalls += 1
        return {
          ok: true,
          status: 200,
          json: async () => ({
            token: 'access-2',
            refreshToken: 'refresh-2',
            username: 'matthew',
            email: 'm@example.com',
            emailVerified: true,
          }),
        }
      }
      rateCalls += 1
      if (rateCalls <= 2) return { ok: false, status: 401, json: async () => ({ message: 'expired' }) }
      return {
        ok: true,
        status: 200,
        json: async () => ({ postId: 7, username: 'matthew', score: 8, averageRating: 8, ratingCount: 1 }),
      }
    })
    vi.stubGlobal('fetch', fetchMock)

    const [a, b] = await Promise.all([ratePost(7, 8), ratePost(7, 9)])

    expect(a.averageRating).toBe(8)
    expect(b.averageRating).toBe(8)
    expect(refreshCalls).toBe(1)
  })

  it('refresh 失敗時清 session 並拋原 401 錯誤', async () => {
    setSession('expired-token', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce({ ok: false, status: 401, json: async () => ({ message: 'expired' }) })
      .mockResolvedValueOnce({ ok: false, status: 401, json: async () => ({ message: 'refresh invalid' }) })
    vi.stubGlobal('fetch', fetchMock)

    await expect(ratePost(7, 8)).rejects.toMatchObject({ status: 401, message: 'expired' })
    expect(isLoggedIn()).toBe(false)
    expect(getRefreshToken()).toBeNull()
  })

  it('/api/auth/ 端點 401 不觸發 refresh', async () => {
    setSession('access-1', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    const fetchMock = vi.fn(async () => ({
      ok: false,
      status: 401,
      json: async () => ({ message: 'Invalid username or password' }),
    }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(login('matthew', 'wrongpass')).rejects.toBeInstanceOf(ApiError)
    expect(fetchMock).toHaveBeenCalledTimes(1)
  })

  it('403 Email not verified 轉繁中提示', async () => {
    setSession('access-1', 'matthew', { refreshToken: 'refresh-1', emailVerified: false })
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: false,
        status: 403,
        json: async () => ({ error: 'Email not verified' }),
      })),
    )

    await expect(ratePost(7, 8)).rejects.toMatchObject({
      status: 403,
      message: '請先驗證 email 後再使用此功能',
    })
  })
})

describe('logout 撤銷 refresh token', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('打 POST /api/auth/logout 後清 session', async () => {
    setSession('access-1', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    const fetchMock = vi.fn(async () => ({ ok: true, status: 204, json: async () => ({}) }))
    vi.stubGlobal('fetch', fetchMock)

    await logout()

    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/auth/logout')
    expect(JSON.parse(String(init.body))).toEqual({ refreshToken: 'refresh-1' })
    expect(isLoggedIn()).toBe(false)
    expect(getRefreshToken()).toBeNull()
  })

  it('撤銷失敗也照樣清 session', async () => {
    setSession('access-1', 'matthew', { refreshToken: 'refresh-1', emailVerified: true })
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({ ok: false, status: 500, json: async () => ({ message: 'boom' }) })),
    )

    await logout()

    expect(isLoggedIn()).toBe(false)
    expect(getRefreshToken()).toBeNull()
  })
})

describe('階段二 API 封裝', () => {
  afterEach(() => {
    vi.unstubAllGlobals()
    clearSession()
  })

  it('getFeed 帶 sort 參數', async () => {
    const { getFeed } = await import('./api')
    const fetchMock = vi.fn(async (_url: string) => ({
      ok: true,
      status: 200,
      json: async () => ({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 }),
    }))
    vi.stubGlobal('fetch', fetchMock)
    await getFeed(0, 20, 'top')
    expect(fetchMock.mock.calls[0][0]).toContain('/api/feed?page=0&size=20&sort=top')
  })

  it('慢請求超過 3 秒發出喚醒提示事件', async () => {
    vi.useFakeTimers()
    try {
      const { getFeed } = await import('./api')
      let resolveFetch: (value: unknown) => void = () => {}
      vi.stubGlobal(
        'fetch',
        vi.fn(
          () =>
            new Promise((resolve) => {
              resolveFetch = resolve
            }),
        ),
      )
      const events: boolean[] = []
      const listener = (e: Event) => events.push(Boolean((e as CustomEvent<boolean>).detail))
      window.addEventListener('mrt:api-slow', listener)
      const promise = getFeed()
      await vi.advanceTimersByTimeAsync(3100)
      expect(events).toEqual([true])
      resolveFetch({
        ok: true,
        status: 200,
        json: async () => ({ content: [], page: 0, size: 20, totalElements: 0, totalPages: 0 }),
      })
      await promise
      expect(events).toEqual([true, false])
      window.removeEventListener('mrt:api-slow', listener)
    } finally {
      vi.useRealTimers()
    }
  })
})
