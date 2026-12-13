import { useState } from 'react'
import { ApiError, followStation, isLoggedIn, unfollowStation } from '../api'

interface Props {
  /** 車站 entry id（轉乘站任一 entry 皆可，後端以站名視為同一實體站）。 */
  stationId: number
  stationName: string
  following: boolean
  onChanged: (following: boolean) => void
  onNeedLogin: () => void
}

/** 追蹤／取消追蹤車站按鈕。未登入時導向登入／註冊頁。 */
export default function FollowButton({ stationId, stationName, following, onChanged, onNeedLogin }: Props) {
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')

  async function handleClick() {
    if (!isLoggedIn()) {
      onNeedLogin()
      return
    }
    setBusy(true)
    setError('')
    try {
      const res = following ? await unfollowStation(stationId) : await followStation(stationId)
      onChanged(res.following)
    } catch (e) {
      setError(e instanceof ApiError ? e.message : '操作失敗，請再試一次')
    } finally {
      setBusy(false)
    }
  }

  return (
    <span className="follow-button-wrap">
      <button
        type="button"
        className={following ? 'follow-button following' : 'follow-button'}
        onClick={handleClick}
        disabled={busy}
        aria-pressed={following}
      >
        {following ? `★ 已追蹤${stationName}站，取消追蹤` : `☆ 追蹤${stationName}站`}
      </button>
      {error && <span className="error"> {error}</span>}
    </span>
  )
}
