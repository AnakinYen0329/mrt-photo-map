import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { clearSession, setSession } from '../api'
import AdminPage from './AdminPage'

describe('AdminPage 審核', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('顯示檢舉清單，下架後重新載入', async () => {
    setSession('admin-token', 'admin-test')
    let hidden = false
    const fetchMock = vi.fn(async (url: string) => {
      if (url.includes('/api/admin/posts/7/hide')) {
        hidden = true
        return { ok: true, status: 200, json: async () => ({ id: 7, hidden: true }) }
      }
      return {
        ok: true,
        status: 200,
        json: async () => [
          {
            reportId: 1,
            postId: 7,
            authorUsername: 'spammer',
            stationName: '淡水',
            caption: '廣告貼文',
            photoUrl: '/uploads/a.jpg',
            reporterUsername: 'matthew',
            reason: 'SPAM',
            details: '一直發廣告',
            status: hidden ? 'ACTIONED' : 'PENDING',
            reportCount: 3,
            postHidden: hidden,
            createdAt: '2026-12-13T12:00:00Z',
          },
        ],
      }
    })
    vi.stubGlobal('fetch', fetchMock)
    render(<AdminPage />)
    expect(await screen.findByText(/垃圾廣告/)).toBeInTheDocument()
    expect(screen.getByText(/共 3 人檢舉/)).toBeInTheDocument()
    fireEvent.click(screen.getByRole('button', { name: '下架貼文' }))
    await waitFor(() => expect(screen.getByText(/已被審核隱藏/)).toBeInTheDocument())
    expect(screen.getByRole('button', { name: '恢復貼文' })).toBeInTheDocument()
  })

  it('非管理員顯示無權限訊息', async () => {
    setSession('test-token', 'matthew')
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: false,
        status: 403,
        json: async () => ({ message: 'Admin only' }),
      })),
    )
    render(<AdminPage />)
    expect(await screen.findByText(/不是管理員/)).toBeInTheDocument()
  })
})
