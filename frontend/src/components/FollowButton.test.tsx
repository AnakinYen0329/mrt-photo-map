import '@testing-library/jest-dom/vitest'
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { clearSession, setSession } from '../api'
import FollowButton from './FollowButton'

describe('FollowButton 追蹤車站', () => {
  afterEach(() => {
    cleanup()
    vi.unstubAllGlobals()
    clearSession()
  })

  it('沒登入按追蹤會要求登入，不打 API', () => {
    const onNeedLogin = vi.fn()
    const fetchMock = vi.fn()
    vi.stubGlobal('fetch', fetchMock)
    render(
      <FollowButton stationId={40} stationName="明德" following={false} onChanged={vi.fn()} onNeedLogin={onNeedLogin} />,
    )
    fireEvent.click(screen.getByRole('button', { name: /追蹤明德站/ }))
    expect(onNeedLogin).toHaveBeenCalledTimes(1)
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('登入後追蹤車站，呼叫 POST /api/me/follows/{id} 並回報 following=true', async () => {
    setSession('test-token', 'matthew')
    const onChanged = vi.fn()
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 200,
      json: async () => ({ stationId: 40, stationName: '明德', code: 'R18', line: '淡水信義線', following: true }),
    }))
    vi.stubGlobal('fetch', fetchMock)
    render(
      <FollowButton stationId={40} stationName="明德" following={false} onChanged={onChanged} onNeedLogin={vi.fn()} />,
    )
    fireEvent.click(screen.getByRole('button', { name: /追蹤明德站/ }))
    await waitFor(() => expect(onChanged).toHaveBeenCalledWith(true))
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/me/follows/40',
      expect.objectContaining({ method: 'POST' }),
    )
  })

  it('已追蹤時按取消追蹤，呼叫 DELETE 並回報 following=false', async () => {
    setSession('test-token', 'matthew')
    const onChanged = vi.fn()
    const fetchMock = vi.fn(async () => ({
      ok: true,
      status: 200,
      json: async () => ({ stationId: 40, stationName: '明德', code: 'R18', line: '淡水信義線', following: false }),
    }))
    vi.stubGlobal('fetch', fetchMock)
    render(
      <FollowButton stationId={40} stationName="明德" following onChanged={onChanged} onNeedLogin={vi.fn()} />,
    )
    fireEvent.click(screen.getByRole('button', { name: /取消追蹤/ }))
    await waitFor(() => expect(onChanged).toHaveBeenCalledWith(false))
    expect(fetchMock).toHaveBeenCalledWith(
      '/api/me/follows/40',
      expect.objectContaining({ method: 'DELETE' }),
    )
  })
})
