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
