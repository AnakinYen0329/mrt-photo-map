import { afterEach, describe, expect, it, vi } from 'vitest'
import type { Station } from './api'
import { clearSession, groupStationsByName, ratePost, resolvePhotoUrl, searchStations, setSession, uploadPost } from './api'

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

  it('2 張照片同一次請求送出（photos 欄位重複帶），只打一次 API', async () => {
    setSession('test-token', 'matthew')
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 201,
      json: async () => ({ id: 9, photos: [{ photoUrl: '/uploads/a.jpg' }, { photoUrl: '/uploads/b.jpg' }] }),
    }))
    vi.stubGlobal('fetch', fetchMock)

    const files = [
      new File(['a'], 'a.jpg', { type: 'image/jpeg' }),
      new File(['b'], 'b.jpg', { type: 'image/jpeg' }),
    ]
    const res = await uploadPost(120, '兩張同一篇', files)

    expect(res.photos).toHaveLength(2)
    expect(fetchMock).toHaveBeenCalledTimes(1)
    const [path, init] = fetchMock.mock.calls[0] as unknown as [string, RequestInit]
    expect(path).toBe('/api/posts')
    const form = init.body as FormData
    expect(form.get('stationId')).toBe('120')
    expect(form.get('caption')).toBe('兩張同一篇')
    expect(form.getAll('photos')).toHaveLength(2)
    expect(form.get('photo')).toBeNull()
  })
})
