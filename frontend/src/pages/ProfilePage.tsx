import { useEffect, useState } from 'react'
import type { Post, Profile } from '../api'
import { ApiError, getProfile, isLoggedIn } from '../api'
import FollowButton from '../components/FollowButton'
import PostCard from '../components/PostCard'

interface Props {
  onNeedLogin: () => void
}

/**
 * 個人頁（需登入）：自己的貼文、追蹤的車站、追蹤車站的最新照片，三區分清楚。
 * 沒有貼文或沒追蹤車站時顯示空狀態說明，不是錯誤畫面。
 */
export default function ProfilePage({ onNeedLogin }: Props) {
  const [profile, setProfile] = useState<Profile | null>(null)
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState('')

  useEffect(() => {
    if (!isLoggedIn()) {
      setLoading(false)
      return
    }
    getProfile()
      .then(setProfile)
      .catch((e) => setError(e instanceof ApiError ? e.message : '載入個人頁失敗，請確認後端已啟動（Port 8083）'))
      .finally(() => setLoading(false))
  }, [])

  function updateMyPost(updated: Post) {
    setProfile((prev) =>
      prev ? { ...prev, myPosts: prev.myPosts.map((p) => (p.id === updated.id ? updated : p)) } : prev,
    )
  }

  function updateFollowedPost(updated: Post) {
    setProfile((prev) =>
      prev
        ? {
            ...prev,
            followedStationPosts: prev.followedStationPosts.map((p) => (p.id === updated.id ? updated : p)),
          }
        : prev,
    )
  }

  function handleUnfollowed(stationName: string) {
    setProfile((prev) =>
      prev
        ? {
            ...prev,
            followedStations: prev.followedStations.filter((s) => s.stationName !== stationName),
            followedStationPosts: prev.followedStationPosts.filter((p) => p.stationName !== stationName),
          }
        : prev,
    )
  }

  if (!isLoggedIn()) {
    return (
      <div className="profile-page">
        <h2>個人頁</h2>
        <p>登入後可以在這裡回看自己上傳的貼文，和追蹤車站的最新照片。</p>
        <button type="button" onClick={onNeedLogin}>
          去登入／註冊
        </button>
      </div>
    )
  }
  if (loading) return <p>載入個人頁中…</p>
  if (error) return <p className="error">{error}</p>
  if (!profile) return <p className="error">載入個人頁失敗</p>

  return (
    <div className="profile-page">
      <h2>{profile.username} 的個人頁</h2>

      <section className="profile-section">
        <h3>我上傳的貼文</h3>
        {profile.myPosts.length === 0 ? (
          <p className="empty-state">你還沒有上傳過照片，到「上傳照片」分享第一張吧。</p>
        ) : (
          profile.myPosts.map((p) => (
            <PostCard key={p.id} post={p} onChanged={updateMyPost} onNeedLogin={onNeedLogin} />
          ))
        )}
      </section>

      <section className="profile-section">
        <h3>我追蹤的車站</h3>
        {profile.followedStations.length === 0 ? (
          <p className="empty-state">你還沒有追蹤任何車站，到地圖點一個車站，按「追蹤」就會出現在這裡。</p>
        ) : (
          <ul className="followed-stations">
            {profile.followedStations.map((s) => (
              <li key={s.stationId}>
                <strong>{s.stationName}</strong>
                <span>
                  {' '}
                  · {s.line} · {s.code}
                </span>{' '}
                <FollowButton
                  stationId={s.stationId}
                  stationName={s.stationName}
                  following
                  onChanged={(following) => {
                    if (!following) handleUnfollowed(s.stationName)
                  }}
                  onNeedLogin={onNeedLogin}
                />
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className="profile-section">
        <h3>追蹤車站的最新照片</h3>
        {profile.followedStations.length === 0 ? (
          <p className="empty-state">追蹤車站後，這裡會顯示那些車站的最新照片。</p>
        ) : profile.followedStationPosts.length === 0 ? (
          <p className="empty-state">你追蹤的車站還沒有人上傳照片。</p>
        ) : (
          profile.followedStationPosts.map((p) => (
            <PostCard key={p.id} post={p} onChanged={updateFollowedPost} onNeedLogin={onNeedLogin} />
          ))
        )}
      </section>
    </div>
  )
}
