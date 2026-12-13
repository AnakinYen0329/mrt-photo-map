import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { clearSession, setSession } from '../api'
import UploadPage from './UploadPage'

describe('UploadPage 上傳後顯示上傳者', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('上傳成功後留在頁面，顯示自己的貼文與上傳者帳號', async () => {
    setSession('test-token', 'matthew')
    const onUploaded = vi.fn()
    vi.stubGlobal(
      'fetch',
      vi.fn(async (path: string) => {
        if (path === '/api/stations') {
          return {
            ok: true,
            status: 200,
            json: async () => [
              { id: 1, code: 'R28', line: '淡水信義線', name: '淡水', latitude: 25.16, longitude: 121.44 },
            ],
          }
        }
        return {
          ok: true,
          status: 201,
          json: async () => ({
            id: 9,
            username: 'matthew',
            stationId: 1,
            stationName: '淡水',
            caption: '河邊黃昏',
            photoUrl: '/uploads/a.jpg',
            thumbnailUrl: '/uploads/a-thumb.jpg',
            photos: [{ photoUrl: '/uploads/a.jpg', thumbnailUrl: '/uploads/a-thumb.jpg' }],
            likeCount: 0,
            averageRating: null,
            ratingCount: 0,
            createdAt: '2026-12-12T12:00:00Z',
          }),
        }
      }),
    )
    const { container } = render(<UploadPage onNeedLogin={vi.fn()} onUploaded={onUploaded} />)
    await screen.findByRole('option', { name: /淡水/ })
    fireEvent.change(screen.getByLabelText(/車站/), { target: { value: '1' } })
    const fileInput = container.querySelector('input[type="file"]') as HTMLInputElement
    fireEvent.change(fileInput, {
      target: { files: [new File(['x'], 'a.jpg', { type: 'image/jpeg' })] },
    })
    fireEvent.click(screen.getByRole('button', { name: '上傳' }))
    await waitFor(() => expect(screen.getByText(/上傳成功/)).toBeInTheDocument())
    expect(screen.getByText(/會以「matthew」的名義顯示/)).toBeInTheDocument()
    expect(screen.getByText('matthew')).toBeInTheDocument()
    expect(screen.getByText('你上傳的')).toBeInTheDocument()
    // 不自動跳走，按鈕才去動態牆
    expect(onUploaded).not.toHaveBeenCalled()
    fireEvent.click(screen.getByRole('button', { name: '去動態牆看' }))
    expect(onUploaded).toHaveBeenCalledTimes(1)
  })
})
