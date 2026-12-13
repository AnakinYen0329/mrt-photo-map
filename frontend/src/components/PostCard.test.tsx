import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import type { Post } from '../api'
import { clearSession, setSession } from '../api'
import PostCard from './PostCard'

const post: Post = {
  id: 7,
  username: 'matthew',
  stationId: 120,
  stationName: '十四張',
  caption: '環狀線第一張',
  photoUrl: '/uploads/a.jpg',
  thumbnailUrl: '/uploads/a-thumb.jpg',
  photos: [{ photoUrl: '/uploads/a.jpg', thumbnailUrl: '/uploads/a-thumb.jpg' }],
  likeCount: 3,
  averageRating: 8.5,
  ratingCount: 2,
  createdAt: '2026-12-11T12:00:00Z',
}

describe('PostCard 評分', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('顯示平均分、評分人數與 1-10 分按鈕', () => {
    render(<PostCard post={post} onChanged={vi.fn()} onNeedLogin={vi.fn()} />)
    expect(screen.getByText(/8\.5 分/)).toBeInTheDocument()
    expect(screen.getByText(/2 人評分/)).toBeInTheDocument()
    for (const n of [1, 5, 10]) {
      expect(screen.getByRole('button', { name: String(n) })).toBeInTheDocument()
    }
  })

  it('明顯顯示上傳者帳號', () => {
    render(<PostCard post={post} onChanged={vi.fn()} onNeedLogin={vi.fn()} />)
    expect(screen.getByText(/由/)).toBeInTheDocument()
    expect(screen.getByText('matthew')).toBeInTheDocument()
    expect(screen.getByText(/上傳/)).toBeInTheDocument()
    expect(screen.queryByText('你上傳的')).not.toBeInTheDocument()
  })

  it('自己的貼文會標示「你上傳的」', () => {
    setSession('test-token', 'matthew')
    render(<PostCard post={post} onChanged={vi.fn()} onNeedLogin={vi.fn()} />)
    expect(screen.getByText('你上傳的')).toBeInTheDocument()
  })

  it('沒登入按評分會要求登入，不打 API', () => {
    const onNeedLogin = vi.fn()
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    render(<PostCard post={post} onChanged={vi.fn()} onNeedLogin={onNeedLogin} />)
    fireEvent.click(screen.getByRole('button', { name: '9' }))
    expect(onNeedLogin).toHaveBeenCalledTimes(1)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('登入後評 9 分，呼叫 rate API 並回報更新後的平均分', async () => {
    setSession('test-token', 'matthew')
    const onChanged = vi.fn()
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: true,
        status: 200,
        json: async () => ({ postId: 7, username: 'matthew', score: 9, averageRating: 8.7, ratingCount: 3 }),
      })),
    )
    render(<PostCard post={post} onChanged={onChanged} onNeedLogin={vi.fn()} />)
    fireEvent.click(screen.getByRole('button', { name: '9' }))
    await waitFor(() => expect(onChanged).toHaveBeenCalledTimes(1))
    expect(onChanged.mock.calls[0][0]).toMatchObject({ id: 7, averageRating: 8.7, ratingCount: 3 })
    expect(screen.getByText(/你給了 9 分/)).toBeInTheDocument()
  })
  it('一篇帶 2 張照片時可切換，顯示 1/2 與 2/2', () => {
    const twoPhotos: Post = {
      ...post,
      photos: [
        { photoUrl: '/uploads/a.jpg', thumbnailUrl: '/uploads/a-thumb.jpg' },
        { photoUrl: '/uploads/b.jpg', thumbnailUrl: '/uploads/b-thumb.jpg' },
      ],
    }
    render(<PostCard post={twoPhotos} onChanged={vi.fn()} onNeedLogin={vi.fn()} />)
    expect(screen.getByText('1 / 2')).toBeInTheDocument()
    expect(screen.getByRole('img')).toHaveAttribute('src', '/uploads/a-thumb.jpg')
    fireEvent.click(screen.getByRole('button', { name: '下一張照片' }))
    expect(screen.getByText('2 / 2')).toBeInTheDocument()
    expect(screen.getByRole('img')).toHaveAttribute('src', '/uploads/b-thumb.jpg')
    fireEvent.click(screen.getByRole('button', { name: '下一張照片' }))
    expect(screen.getByText('1 / 2')).toBeInTheDocument()
  })
})
