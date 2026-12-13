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
    fireEvent.change(screen.getByLabelText('選擇車站'), { target: { value: '1' } })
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

describe('UploadPage 選照片入口', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('相簿入口不帶 capture（開相簿），拍照入口才帶 capture', async () => {
    setSession('test-token', 'matthew')
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({ ok: true, status: 200, json: async () => [] })),
    )
    const { container } = render(<UploadPage onNeedLogin={vi.fn()} onUploaded={vi.fn()} />)
    expect(screen.getByRole('button', { name: /從相簿選/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /拍照/ })).toBeInTheDocument()
    const inputs = [...container.querySelectorAll('input[type="file"]')] as HTMLInputElement[]
    expect(inputs).toHaveLength(2)
    // 第一個是相簿：不能有 capture，否則手機只開相機
    expect(inputs[0].hasAttribute('capture')).toBe(false)
    expect(inputs[0].accept).toContain('image/jpeg')
    expect(inputs[0].hasAttribute('multiple')).toBe(false)
    expect(inputs[1].getAttribute('capture')).toBe('environment')
  })
})

describe('UploadPage 車站搜尋', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('搜尋站名/代碼過濾車站選項', async () => {
    setSession('test-token', 'matthew')
    vi.stubGlobal(
      'fetch',
      vi.fn(async () => ({
        ok: true,
        status: 200,
        json: async () => [
          { id: 1, code: 'R28', line: '淡水信義線', name: '淡水', latitude: 25.16, longitude: 121.44 },
          { id: 2, code: 'R03', line: '淡水信義線', name: '台北101/世貿', latitude: 25.03, longitude: 121.56 },
          { id: 3, code: 'BL12', line: '板南線', name: '台北車站', latitude: 25.04, longitude: 121.51 },
        ],
      })),
    )
    render(<UploadPage onNeedLogin={vi.fn()} onUploaded={vi.fn()} />)
    await screen.findByRole('option', { name: /淡水（/ })
    fireEvent.change(screen.getByLabelText('搜尋車站'), { target: { value: '101' } })
    expect(screen.getByRole('option', { name: /台北101/ })).toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /淡水（/ })).not.toBeInTheDocument()
    fireEvent.change(screen.getByLabelText('搜尋車站'), { target: { value: 'BL12' } })
    expect(screen.getByRole('option', { name: /台北車站/ })).toBeInTheDocument()
    expect(screen.queryByRole('option', { name: /台北101/ })).not.toBeInTheDocument()
  })
})
